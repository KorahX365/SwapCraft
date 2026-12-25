package dev.swapcraft.friends

import com.google.gson.Gson
import com.google.gson.JsonObject
import dev.hopline.client.InviteFields
import dev.hopline.client.status.HostStatusSources
import dev.swapcraft.config.SwapCraftConfig
import dev.swapcraft.config.WorldCodeStore
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.Executors

data class OnlineFriendStatus(
    val friendId: String,
    val playerName: String,
    val mcVersion: String,
    val mode: String,
    val worldCode: String,
    val joinTarget: String,
    val updatedAt: Long,
)

data class ActiveWorldSession(
    val friendId: String,
    val playerName: String,
    val mcVersion: String,
    val worldCode: String,
    val joinTarget: String,
)

object PresenceClient {
    private const val BASE_URL = "https://swapcraft-presence.diegocaravantesmonleon.workers.dev"
    private val gson = Gson()
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SwapCraft-Presence").apply { isDaemon = true }
    }
    private val http: HttpClient by lazy {
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build()
    }

    fun localMcVersion(): String = FabricLoader.getInstance()
        .getModContainer("minecraft")
        .map { it.metadata.version.friendlyString }
        .orElse("unknown")

    fun isVersionCompatible(remoteMcVersion: String): Boolean =
        remoteMcVersion == localMcVersion()

    fun publishPresenceAsync(mc: Minecraft) {
        val playerName = mc.user.name
        val mcVer = localMcVersion()
        val cfg = SwapCraftConfig.settings

        val (mode, worldCode, joinTarget) = when {
            mc.hasSingleplayerServer() -> {
                val code = WorldCodeStore.currentWorldCode().orEmpty()
                val invite = runCatching { HostStatusSources.active()?.inviteCode() }.getOrNull().orEmpty()
                if (cfg.shareWorldWithFriends && invite.isNotEmpty()) {
                    Triple("friends_world", code, invite)
                } else {
                    Triple("private", code, "")
                }
            }
            mc.currentServer != null -> {
                val srv = mc.currentServer!!
                when {
                    InviteFields.isInvite(srv.ip) -> Triple("friends_world", "", srv.ip)
                    !srv.isLan -> Triple("public_server", "", srv.ip)
                    else -> Triple("private", "", "")
                }
            }
            else -> Triple("menu", "", "")
        }

        val payload = JsonObject().apply {
            addProperty("friend_id", FriendsStore.myFriendId())
            addProperty("player_name", playerName)
            addProperty("mc_version", mcVer)
            addProperty("mode", mode)
            addProperty("world_code", worldCode)
            addProperty("join_target", joinTarget)
        }

        executor.submit {
            runCatching {
                val req = HttpRequest.newBuilder(URI.create("$BASE_URL/v1/presence"))
                    .timeout(Duration.ofSeconds(4))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload)))
                    .build()
                http.send(req, HttpResponse.BodyHandlers.discarding())
            }
        }
    }

    fun fetchFriendsStatusAsync(onResult: (List<OnlineFriendStatus>) -> Unit) {
        val ids = FriendsStore.listFriends().map { it.friendId }
        if (ids.isEmpty()) {
            onResult(emptyList())
            return
        }
        val body = gson.toJson(mapOf("friend_ids" to ids))
        executor.submit {
            val result = runCatching {
                val req = HttpRequest.newBuilder(URI.create("$BASE_URL/v1/friends/status"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build()
                val res = http.send(req, HttpResponse.BodyHandlers.ofString())
                if (res.statusCode() != 200) return@runCatching emptyList()
                val root = gson.fromJson(res.body(), JsonObject::class.java)
                val arr = root.getAsJsonArray("friends") ?: return@runCatching emptyList()
                arr.mapNotNull { el ->
                    val o = el.asJsonObject
                    OnlineFriendStatus(
                        friendId = o.get("friend_id")?.asString ?: return@mapNotNull null,
                        playerName = o.get("player_name")?.asString ?: "Player",
                        mcVersion = o.get("mc_version")?.asString ?: "unknown",
                        mode = o.get("mode")?.asString ?: "menu",
                        worldCode = o.get("world_code")?.asString ?: "",
                        joinTarget = o.get("join_target")?.asString ?: "",
                        updatedAt = o.get("updated_at")?.asLong ?: 0L,
                    )
                }
            }.getOrElse { emptyList() }
            onResult(result)
        }
    }

    fun checkWorldSessionAsync(worldCode: String, onFound: (ActiveWorldSession) -> Unit) {
        if (worldCode.isBlank()) return
        val encoded = URLEncoder.encode(worldCode, StandardCharsets.UTF_8)
        executor.submit {
            val found = runCatching {
                val req = HttpRequest.newBuilder(URI.create("$BASE_URL/v1/world-session?code=$encoded"))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build()
                val res = http.send(req, HttpResponse.BodyHandlers.ofString())
                if (res.statusCode() != 200) return@runCatching null
                val root = gson.fromJson(res.body(), JsonObject::class.java)
                val s = root.get("session")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching null
                val fId = s.get("friend_id")?.asString ?: return@runCatching null
                if (fId == FriendsStore.myFriendId()) return@runCatching null
                ActiveWorldSession(
                    friendId = fId,
                    playerName = s.get("player_name")?.asString ?: "Friend",
                    mcVersion = s.get("mc_version")?.asString ?: "unknown",
                    worldCode = s.get("world_code")?.asString ?: worldCode,
                    joinTarget = s.get("join_target")?.asString ?: "",
                )
            }.getOrNull()
            if (found != null) onFound(found)
        }
    }

    fun publishHandoffTarget(handoffKey: String, inviteCode: String) {
        if (handoffKey.isBlank() || inviteCode.isBlank()) return
        val mc = Minecraft.getInstance()
        val payload = JsonObject().apply {
            addProperty("friend_id", "handoff_${handoffKey.take(32)}")
            addProperty("player_name", mc.user.name)
            addProperty("mc_version", localMcVersion())
            addProperty("mode", "friends_world")
            addProperty("world_code", handoffKey)
            addProperty("join_target", inviteCode)
        }
        runCatching {
            val req = HttpRequest.newBuilder(URI.create("$BASE_URL/v1/presence"))
                .timeout(Duration.ofSeconds(4))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload)))
                .build()
            http.send(req, HttpResponse.BodyHandlers.discarding())
        }
    }

    fun awaitHandoffTarget(handoffKey: String, timeoutMs: Long = 7000L): String? {
        if (handoffKey.isBlank()) return null
        val encoded = URLEncoder.encode(handoffKey, StandardCharsets.UTF_8)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val invite = runCatching {
                val req = HttpRequest.newBuilder(URI.create("$BASE_URL/v1/world-session?code=$encoded"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build()
                val res = http.send(req, HttpResponse.BodyHandlers.ofString())
                if (res.statusCode() != 200) return@runCatching null
                val root = gson.fromJson(res.body(), JsonObject::class.java)
                val s = root.get("session")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching null
                s.get("join_target")?.asString?.takeIf { InviteFields.isInvite(it) }
            }.getOrNull()
            if (invite != null) return invite
            Thread.sleep(300L)
        }
        return null
    }
}
