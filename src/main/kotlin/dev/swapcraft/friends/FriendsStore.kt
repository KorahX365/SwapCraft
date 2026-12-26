package dev.swapcraft.friends

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import dev.swapcraft.config.SwapCraftConfig
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

data class FriendRecord(
    val friendId: String,
    val name: String,
    val addedAt: Long = System.currentTimeMillis(),
)

object FriendsStore {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val listType = object : TypeToken<MutableList<FriendRecord>>() {}.type
    private val path: Path by lazy {
        FabricLoader.getInstance().configDir.resolve("swapcraft_friends.json")
    }

    @Volatile
    private var cache: MutableList<FriendRecord> = load()

    fun myFriendId(): String {
        val hex = SwapCraftConfig.settings.installId
            .replace("-", "")
            .uppercase()
            .filter { it in '0'..'9' || it in 'A'..'F' }
            .padEnd(8, '0')
            .take(8)
        return "KX-${hex.substring(0, 4)}-${hex.substring(4, 8)}"
    }

    private fun load(): MutableList<FriendRecord> {
        return runCatching {
            if (Files.exists(path)) {
                gson.fromJson<MutableList<FriendRecord>>(Files.readString(path), listType) ?: mutableListOf()
            } else {
                mutableListOf()
            }
        }.getOrElse { mutableListOf() }
    }

    @Synchronized
    private fun save() {
        runCatching {
            Files.createDirectories(path.parent)
            Files.writeString(path, gson.toJson(cache))
        }
    }

    @Synchronized
    fun listFriends(): List<FriendRecord> = cache.toList()

    @Synchronized
    fun isFriend(friendId: String): Boolean = cache.any { it.friendId == friendId }

    @Synchronized
    fun addFriend(friendId: String, name: String): Boolean {
        val cleanId = friendId.trim().uppercase()
        if (cleanId.length < 4 || cleanId == myFriendId()) return false
        val cleanName = name.trim().ifEmpty { cleanId }
        val idx = cache.indexOfFirst { it.friendId.equals(cleanId, ignoreCase = true) }
        if (idx >= 0) {
            cache[idx] = cache[idx].copy(name = cleanName)
        } else {
            cache.add(FriendRecord(friendId = cleanId, name = cleanName))
        }
        save()
        return true
    }

    @Synchronized
    fun removeFriend(friendId: String) {
        if (cache.removeAll { it.friendId == friendId }) {
            save()
        }
    }
}
