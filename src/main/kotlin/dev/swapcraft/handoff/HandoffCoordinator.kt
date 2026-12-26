package dev.swapcraft.handoff

import dev.hopline.client.HoplineClient
import dev.hopline.client.InviteFields
import dev.hopline.compat.connectToServer
import dev.hopline.compat.currentScreen
import dev.hopline.compat.leaveWorld
import dev.hopline.compat.openLocalWorld
import dev.hopline.compat.otherServerData
import dev.hopline.compat.publishLan
import dev.hopline.compat.show
import dev.swapcraft.SwapCraftMod
import dev.swapcraft.config.SwapCraftConfig
import dev.swapcraft.config.WorldCodeStore
import dev.swapcraft.friends.PresenceClient
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.metrics.SystemSnapshot
import dev.swapcraft.sync.WorldSnapshotSync
import dev.swapcraft.telemetry.TelemetryClient
import dev.swapcraft.ui.ActiveSessionPromptScreen
import dev.swapcraft.ui.HandoffProgressScreen
import io.netty.buffer.Unpooled
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.client.resources.language.I18n
import net.minecraft.client.server.IntegratedServer
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.storage.LevelResource
//? if >=1.20.5 {
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.ClientboundTransferPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
//?}
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object SwapCraftChannels {
    private fun id(path: String): Identifier =
        //? if >=1.21 {
        Identifier.fromNamespaceAndPath("swapcraft", path)
        //?} else {
        /*Identifier("swapcraft", path)*/
        //?}

    val METRICS = id("metrics")
    val HANDOFF_OFFER = id("handoff_offer")
    val HANDOFF_READY = id("handoff_ready")
    val WORLD_CHUNK = id("world_chunk")
    val HANDOFF_TRANSFERRING = id("handoff_transferring")
    val RECONNECT = id("reconnect")
}

//? if >=1.20.5 {
data class MetricsPayload(
    val score: Double,
    val isBusy: Boolean,
    val cpuLoadPercent: Double,
    val freeMemoryMb: Long,
    val friendId: String = "",
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<MetricsPayload>(SwapCraftChannels.METRICS)
        val CODEC: StreamCodec<FriendlyByteBuf, MetricsPayload> = StreamCodec.of(
            { buf, p -> p.write(buf) },
            { buf -> read(buf) },
        )

        fun read(buf: FriendlyByteBuf) = MetricsPayload(
            score = buf.readDouble(),
            isBusy = buf.readBoolean(),
            cpuLoadPercent = buf.readDouble(),
            freeMemoryMb = buf.readLong(),
            friendId = buf.readUtf(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeDouble(score)
        buf.writeBoolean(isBusy)
        buf.writeDouble(cpuLoadPercent)
        buf.writeLong(freeMemoryMb)
        buf.writeUtf(friendId)
    }
}

data class HandoffOfferPayload(
    val autoTakeover: Boolean,
    val currentHostName: String,
    val currentHostScore: Double,
    val isManual: Boolean = false,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<HandoffOfferPayload>(SwapCraftChannels.HANDOFF_OFFER)
        val CODEC: StreamCodec<FriendlyByteBuf, HandoffOfferPayload> = StreamCodec.of(
            { buf, p -> p.write(buf) },
            { buf -> read(buf) },
        )

        fun read(buf: FriendlyByteBuf) = HandoffOfferPayload(
            autoTakeover = buf.readBoolean(),
            currentHostName = buf.readUtf(),
            currentHostScore = buf.readDouble(),
            isManual = buf.readBoolean(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeBoolean(autoTakeover)
        buf.writeUtf(currentHostName)
        buf.writeDouble(currentHostScore)
        buf.writeBoolean(isManual)
    }
}

data class HandoffReadyPayload(
    val phase: Int,
    val accepted: Boolean,
    val targetHost: String,
    val targetPort: Int,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        const val PHASE_ACCEPT = 0
        const val PHASE_WORLD_READY = 1

        val TYPE = CustomPacketPayload.Type<HandoffReadyPayload>(SwapCraftChannels.HANDOFF_READY)
        val CODEC: StreamCodec<FriendlyByteBuf, HandoffReadyPayload> = StreamCodec.of(
            { buf, p -> p.write(buf) },
            { buf -> read(buf) },
        )

        fun read(buf: FriendlyByteBuf) = HandoffReadyPayload(
            phase = buf.readInt(),
            accepted = buf.readBoolean(),
            targetHost = buf.readUtf(),
            targetPort = buf.readInt(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeInt(phase)
        buf.writeBoolean(accepted)
        buf.writeUtf(targetHost)
        buf.writeInt(targetPort)
    }
}

data class WorldChunkPayload(
    val transferId: String,
    val worldId: String,
    val chunkIndex: Int,
    val totalChunks: Int,
    val data: ByteArray,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<WorldChunkPayload>(SwapCraftChannels.WORLD_CHUNK)
        val CODEC: StreamCodec<FriendlyByteBuf, WorldChunkPayload> = StreamCodec.of(
            { buf, p -> p.write(buf) },
            { buf -> read(buf) },
        )

        fun read(buf: FriendlyByteBuf) = WorldChunkPayload(
            transferId = buf.readUtf(),
            worldId = buf.readUtf(),
            chunkIndex = buf.readInt(),
            totalChunks = buf.readInt(),
            data = buf.readByteArray(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(transferId)
        buf.writeUtf(worldId)
        buf.writeInt(chunkIndex)
        buf.writeInt(totalChunks)
        buf.writeByteArray(data)
    }
}

data class HandoffTransferringPayload(
    val newHostName: String,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<HandoffTransferringPayload>(SwapCraftChannels.HANDOFF_TRANSFERRING)
        val CODEC: StreamCodec<FriendlyByteBuf, HandoffTransferringPayload> = StreamCodec.of(
            { buf, p -> p.write(buf) },
            { buf -> read(buf) },
        )

        fun read(buf: FriendlyByteBuf) = HandoffTransferringPayload(buf.readUtf())
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(newHostName)
    }
}
//?} else {
/*data class MetricsPayload(
    val score: Double,
    val isBusy: Boolean,
    val cpuLoadPercent: Double,
    val freeMemoryMb: Long,
    val friendId: String = "",
) {
    companion object {
        fun read(buf: FriendlyByteBuf) = MetricsPayload(
            score = buf.readDouble(),
            isBusy = buf.readBoolean(),
            cpuLoadPercent = buf.readDouble(),
            freeMemoryMb = buf.readLong(),
            friendId = buf.readUtf(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeDouble(score)
        buf.writeBoolean(isBusy)
        buf.writeDouble(cpuLoadPercent)
        buf.writeLong(freeMemoryMb)
        buf.writeUtf(friendId)
    }
}

data class HandoffOfferPayload(
    val autoTakeover: Boolean,
    val currentHostName: String,
    val currentHostScore: Double,
    val isManual: Boolean = false,
) {
    companion object {
        fun read(buf: FriendlyByteBuf) = HandoffOfferPayload(
            autoTakeover = buf.readBoolean(),
            currentHostName = buf.readUtf(),
            currentHostScore = buf.readDouble(),
            isManual = buf.readBoolean(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeBoolean(autoTakeover)
        buf.writeUtf(currentHostName)
        buf.writeDouble(currentHostScore)
        buf.writeBoolean(isManual)
    }
}

data class HandoffReadyPayload(
    val phase: Int,
    val accepted: Boolean,
    val targetHost: String,
    val targetPort: Int,
) {
    companion object {
        const val PHASE_ACCEPT = 0
        const val PHASE_WORLD_READY = 1

        fun read(buf: FriendlyByteBuf) = HandoffReadyPayload(
            phase = buf.readInt(),
            accepted = buf.readBoolean(),
            targetHost = buf.readUtf(),
            targetPort = buf.readInt(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeInt(phase)
        buf.writeBoolean(accepted)
        buf.writeUtf(targetHost)
        buf.writeInt(targetPort)
    }
}

data class WorldChunkPayload(
    val transferId: String,
    val worldId: String,
    val chunkIndex: Int,
    val totalChunks: Int,
    val data: ByteArray,
) {
    companion object {
        fun read(buf: FriendlyByteBuf) = WorldChunkPayload(
            transferId = buf.readUtf(),
            worldId = buf.readUtf(),
            chunkIndex = buf.readInt(),
            totalChunks = buf.readInt(),
            data = buf.readByteArray(),
        )
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(transferId)
        buf.writeUtf(worldId)
        buf.writeInt(chunkIndex)
        buf.writeInt(totalChunks)
        buf.writeByteArray(data)
    }
}

data class HandoffTransferringPayload(
    val newHostName: String,
) {
    companion object {
        fun read(buf: FriendlyByteBuf) = HandoffTransferringPayload(buf.readUtf())
    }

    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(newHostName)
    }
}*/
//?}

data class HostSummary(val name: String, val score: Double)
data class PeerEntry(val uuid: UUID, val name: String, val score: Double, val isBusy: Boolean, val isOp: Boolean = false, val friendId: String = "")
data class ScoreSeries(val name: String, val points: List<Double>)

object HandoffCoordinator {
    private const val MAX_SCORE_HISTORY = 48
    private const val BACKUP_PREFIX = "backup:"

    private val latestGuestMetrics = ConcurrentHashMap<UUID, Pair<String, SystemSnapshot>>()
    private val peerFriendIds = ConcurrentHashMap<UUID, String>()
    private val declinedByPlayer = ConcurrentHashMap<UUID, Boolean>()
    private val evaluatedJoinPeers = ConcurrentHashMap.newKeySet<UUID>()
    private val scoreHistory = ConcurrentHashMap<String, ArrayDeque<Double>>()
    private val handoffInProgress = AtomicBoolean(false)
    private val backupInProgress = AtomicBoolean(false)
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SwapCraft-IO").apply { isDaemon = true }
    }

    private var incomingTransferId: String? = null
    private var incomingChunks: Array<ByteArray?>? = null
    private var incomingReceived = 0
    private var activeProgressScreen: HandoffProgressScreen? = null

    @Volatile
    private var lastHostSampleAtMs: Long = 0L

    @Volatile
    private var lastBackupSentAtMs: Long = 0L

    @Volatile
    var latestBackupWorldId: String? = null
        private set

    @Volatile
    var pendingPublishAfterLoad: Boolean = false

    @Volatile
    private var handoffTargetUuid: UUID? = null

    fun cancelHandoff() {
        handoffInProgress.set(false)
        handoffTargetUuid = null
        val mc = Minecraft.getInstance()
        mc.execute {
            activeProgressScreen = null
            if (mc.currentScreen is HandoffProgressScreen) {
                mc.show(null)
            }
        }
    }

    private fun recordScoreSample(name: String, score: Double) {
        synchronized(scoreHistory) {
            val q = scoreHistory.getOrPut(name) { ArrayDeque(MAX_SCORE_HISTORY) }
            if (q.size >= MAX_SCORE_HISTORY) q.removeFirst()
            q.addLast(score)
        }
    }

    fun scoreHistorySnapshot(): List<ScoreSeries> {
        synchronized(scoreHistory) {
            return scoreHistory.entries.map { (name, q) -> ScoreSeries(name, q.toList()) }
        }
    }

    fun currentHostSummary(): HostSummary {
        val mc = Minecraft.getInstance()
        val snap = ResourceMonitor.sample()
        val name = mc.singleplayerServer?.singleplayerProfile?.name ?: mc.user.name
        val now = System.currentTimeMillis()
        if (mc.hasSingleplayerServer() && now - lastHostSampleAtMs >= 5000L) {
            lastHostSampleAtMs = now
            recordScoreSample(name, snap.score)
        }
        return HostSummary(name = name, score = snap.score)
    }

    fun peerSnapshotsSummary(): List<String> =
        latestGuestMetrics.values.map { (name, s) -> "$name (${s.score.toInt()})" }

    fun peerEntries(): List<PeerEntry> {
        val server = Minecraft.getInstance().singleplayerServer
        return latestGuestMetrics.entries.map { (uuid, pair) ->
            val player = server?.playerList?.getPlayer(uuid)
            val isOp = if (server != null && player != null) isPlayerOp(server, player) else false
            PeerEntry(uuid = uuid, name = pair.first, score = pair.second.score, isBusy = pair.second.isBusy, isOp = isOp, friendId = peerFriendIds[uuid].orEmpty())
        }
    }

    private fun isPlayerOp(server: MinecraftServer, player: ServerPlayer): Boolean {
        //? if >=1.21.11 {
        return server.playerList.isOp(player.nameAndId())
        //?} else {
        /*return server.playerList.isOp(player.gameProfile)*/
        //?}
    }

    fun togglePlayerOp(targetUuid: UUID): Boolean? {
        val server = Minecraft.getInstance().singleplayerServer ?: return null
        val player = server.playerList.getPlayer(targetUuid) ?: return null
        val currentlyOp = isPlayerOp(server, player)
        val nextOp = !currentlyOp
        server.execute {
            //? if >=1.21.11 {
            val key = player.nameAndId()
            //?} else {
            /*val key = player.gameProfile*/
            //?}
            if (nextOp) server.playerList.op(key) else server.playerList.deop(key)
        }
        return nextOp
    }

    fun requestManualHandoff(targetUuid: UUID): Boolean {
        val server = Minecraft.getInstance().singleplayerServer ?: return false
        if (!handoffInProgress.compareAndSet(false, true)) return false
        handoffTargetUuid = targetUuid
        val player = server.playerList.getPlayer(targetUuid)
        if (player == null) {
            handoffTargetUuid = null
            handoffInProgress.set(false)
            return false
        }
        val hostSnap = ResourceMonitor.sample()
        val hostName = server.singleplayerProfile?.name ?: "Host"
        val offer = HandoffOfferPayload(
            autoTakeover = false,
            currentHostName = hostName,
            currentHostScore = hostSnap.score,
            isManual = true,
        )
        server.execute {
            if (!player.hasDisconnected()) {
                sendOfferPacket(player, offer)
            } else {
                handoffInProgress.set(false)
            }
        }
        return true
    }

    fun onGuestMetrics(
        server: MinecraftServer,
        player: ServerPlayer,
        metrics: MetricsPayload,
        sendOffer: (ServerPlayer, HandoffOfferPayload) -> Unit,
    ) {
        val playerName = player.name.string
        val snap = SystemSnapshot(
            cores = 0,
            freeMemoryMb = metrics.freeMemoryMb,
            totalMemoryMb = 0,
            cpuLoadPercent = metrics.cpuLoadPercent,
            isBusy = metrics.isBusy,
            score = metrics.score,
        )
        latestGuestMetrics[player.uuid] = playerName to snap
        if (metrics.friendId.isNotBlank()) {
            peerFriendIds[player.uuid] = metrics.friendId
        }
        recordScoreSample(playerName, snap.score)

        val isNewJoin = evaluatedJoinPeers.add(player.uuid)
        val cfg = SwapCraftConfig.settings
        if (!cfg.autoSwapEnabled) return
        if (cfg.autoSwapOnJoinOnly && !isNewJoin) return
        if (handoffInProgress.get()) return
        if (player.uuid == server.singleplayerProfile?.id) return
        if (declinedByPlayer[player.uuid] == true) return

        val hostSnap = ResourceMonitor.sample()
        recordScoreSample(server.singleplayerProfile?.name ?: "Host", hostSnap.score)
        if (ResourceMonitor.isSubstantiallyBetter(snap.score, hostSnap.score)) {
            if (handoffInProgress.compareAndSet(false, true)) {
                handoffTargetUuid = player.uuid
                val hostName = server.singleplayerProfile?.name ?: "Host"
                sendOffer(
                    player,
                    HandoffOfferPayload(
                        autoTakeover = !snap.isBusy,
                        currentHostName = hostName,
                        currentHostScore = hostSnap.score,
                    ),
                )
            }
        }
    }

    fun onHandoffReady(server: MinecraftServer, player: ServerPlayer, payload: HandoffReadyPayload) {
        if (!payload.accepted) {
            declinedByPlayer[player.uuid] = true
            handoffInProgress.set(false)
            return
        }

        if (payload.phase == HandoffReadyPayload.PHASE_ACCEPT) {
            val newHostName = player.name.string
            for (other in server.playerList.players) {
                if (other.uuid != player.uuid) {
                    sendTransferring(other, HandoffTransferringPayload(newHostName))
                }
            }

            val worldDir = server.getWorldPath(LevelResource.ROOT)
            val saveFuture = CompletableFuture<Unit>()
            server.execute {
                server.saveAllChunks(false, true, true)
                saveFuture.complete(Unit)
            }

            ioExecutor.submit {
                try {
                    val startedAt = System.currentTimeMillis()
                    saveFuture.get()
                    val packed = WorldSnapshotSync.packWorld(worldDir)
                    val chunks = WorldSnapshotSync.chunkArchive(packed.archiveBytes)
                    val transferId = UUID.randomUUID().toString().take(8)
                    val worldId = "swapcraft_$transferId"
                    TelemetryClient.sendHandoff(
                        durationMs = System.currentTimeMillis() - startedAt,
                        archiveKb = packed.archiveBytes.size / 1024,
                    )
                    SwapCraftMod.LOG.info(
                        "Streaming world {} ({} files, {} KB compressed in {} chunks) to {}",
                        worldId,
                        packed.fileCount,
                        packed.archiveBytes.size / 1024,
                        chunks.size,
                        newHostName,
                    )
                    chunks.forEachIndexed { idx, bytes ->
                        server.execute {
                            if (!player.hasDisconnected()) {
                                sendWorldChunk(player, WorldChunkPayload(transferId, worldId, idx, chunks.size, bytes))
                            }
                        }
                    }
                } catch (t: Throwable) {
                    SwapCraftMod.LOG.error("Failed to pack/stream world for handoff", t)
                    handoffInProgress.set(false)
                }
            }
            return
        }

        if (payload.phase == HandoffReadyPayload.PHASE_WORLD_READY) {
            SwapCraftMod.LOG.info(
                "New host {} is ready at {}:{}",
                player.name.string,
                payload.targetHost,
                payload.targetPort,
            )
        }

        ioExecutor.submit {
            Thread.sleep(1500L)
            SwapCraftMod.LOG.info("Reconnecting players to handoff target (hoplineInvite={})", InviteFields.isInvite(payload.targetHost))

            server.execute {
                for (other in server.playerList.players) {
                    if (other.uuid != player.uuid) {
                        sendTransferToPeer(other, payload.targetHost, payload.targetPort)
                    }
                }
                handoffInProgress.set(false)

                val mc = Minecraft.getInstance()
                mc.execute {
                    reconnectClient(payload.targetHost, payload.targetPort)
                }
            }
        }
    }

    fun reconnectClient(targetHost: String, targetPort: Int) {
        val mc = Minecraft.getInstance()
        val screen = activeProgressScreen ?: HandoffProgressScreen(
            I18n.get("swapcraft.progress.connecting_title"),
            "$targetHost:$targetPort",
            0.9,
        )
        SwapCraftMod.LOG.info("Reconnecting client to {}:{}", targetHost, targetPort)
        mc.leaveWorld(screen)
        if (InviteFields.isInvite(targetHost)) {
            InviteFields.join(screen, otherServerData("SwapCraft", targetHost))
        } else {
            connectToServer(
                screen,
                mc,
                ServerAddress.parseString("$targetHost:$targetPort"),
                otherServerData("SwapCraft", "$targetHost:$targetPort"),
            )
        }
    }

    private fun sendOfferPacket(player: ServerPlayer, payload: HandoffOfferPayload) {
        //? if >=1.20.5 {
        ServerPlayNetworking.send(player, payload)
        //?} else {
        /*val out = FriendlyByteBuf(Unpooled.buffer())
        payload.write(out)
        ServerPlayNetworking.send(player, SwapCraftChannels.HANDOFF_OFFER, out)*/
        //?}
    }

    private fun sendTransferring(player: ServerPlayer, payload: HandoffTransferringPayload) {
        //? if >=1.20.5 {
        ServerPlayNetworking.send(player, payload)
        //?} else {
        /*val buf = FriendlyByteBuf(Unpooled.buffer())
        payload.write(buf)
        ServerPlayNetworking.send(player, SwapCraftChannels.HANDOFF_TRANSFERRING, buf)*/
        //?}
    }

    private fun sendWorldChunk(player: ServerPlayer, payload: WorldChunkPayload) {
        //? if >=1.20.5 {
        ServerPlayNetworking.send(player, payload)
        //?} else {
        /*val buf = FriendlyByteBuf(Unpooled.buffer())
        payload.write(buf)
        ServerPlayNetworking.send(player, SwapCraftChannels.WORLD_CHUNK, buf)*/
        //?}
    }

    private fun sendTransferToPeer(player: ServerPlayer, host: String, port: Int) {
        //? if >=26.4 {
        player.connection.send(ClientboundTransferPacket(host, port, emptyMap()))
        //?} else if >=1.20.5 {
        /*player.connection.send(ClientboundTransferPacket(host, port))*/
        //?} else {
        /*val buf = FriendlyByteBuf(Unpooled.buffer())
        buf.writeUtf(host)
        buf.writeInt(port)
        ServerPlayNetworking.send(player, SwapCraftChannels.RECONNECT, buf)*/
        //?}
    }

    fun onClientOffer(offer: HandoffOfferPayload, sendReady: (HandoffReadyPayload) -> Unit) {
        val snap = ResourceMonitor.sample()
        val shouldAuto = !offer.isManual && offer.autoTakeover && (!snap.isBusy || !SwapCraftConfig.settings.askWhenBusy)
        if (shouldAuto) {
            showProgress(I18n.get("swapcraft.progress.accept_title"), I18n.get("swapcraft.progress.accept_detail"), 0.1)
            sendReady(HandoffReadyPayload(HandoffReadyPayload.PHASE_ACCEPT, accepted = true, targetHost = "", targetPort = 0))
            return
        }
        val mc = Minecraft.getInstance()
        mc.execute {
            mc.show(
                TakeoverConfirmScreen(
                    parent = mc.currentScreen,
                    currentHostName = offer.currentHostName,
                    currentHostScore = offer.currentHostScore,
                    localScore = snap.score,
                    cpuLoadPercent = snap.cpuLoadPercent,
                    freeRamMb = snap.freeMemoryMb,
                    isManual = offer.isManual,
                ) { accepted ->
                    if (accepted) {
                        showProgress(I18n.get("swapcraft.progress.accept_title"), I18n.get("swapcraft.progress.accept_detail"), 0.1)
                    }
                    sendReady(
                        HandoffReadyPayload(
                            phase = HandoffReadyPayload.PHASE_ACCEPT,
                            accepted = accepted,
                            targetHost = "",
                            targetPort = 0,
                        )
                    )
                }
            )
        }
    }

    fun onWorldChunk(payload: WorldChunkPayload, sendReady: (HandoffReadyPayload) -> Unit) {
        if (incomingTransferId != payload.transferId) {
            incomingTransferId = payload.transferId
            incomingChunks = arrayOfNulls(payload.totalChunks)
            incomingReceived = 0
        }
        val arr = incomingChunks ?: return
        if (payload.chunkIndex in arr.indices && arr[payload.chunkIndex] == null) {
            arr[payload.chunkIndex] = payload.data
            incomingReceived++
        }

        val isBackup = payload.worldId.startsWith(BACKUP_PREFIX)
        if (!isBackup) {
            val pct = 0.15 + 0.65 * (incomingReceived.toDouble() / payload.totalChunks.coerceAtLeast(1))
            showProgress(
                I18n.get("swapcraft.progress.receiving_title"),
                I18n.get("swapcraft.progress.receiving_detail", incomingReceived, payload.totalChunks),
                pct,
            )
        }

        if (incomingReceived >= payload.totalChunks) {
            val completedChunks = arr.filterNotNull()
            incomingTransferId = null
            incomingChunks = null

            ioExecutor.submit {
                try {
                    if (!isBackup) {
                        showProgress(I18n.get("swapcraft.progress.unpack_title"), I18n.get("swapcraft.progress.unpack_detail"), 0.85)
                    }
                    val baos = ByteArrayOutputStream()
                    for (c in completedChunks) baos.write(c)

                    val mc = Minecraft.getInstance()
                    val cleanWorldId = payload.worldId.removePrefix(BACKUP_PREFIX)
                    val targetDir = mc.gameDirectory.toPath().resolve("saves").resolve(cleanWorldId)
                    WorldSnapshotSync.unpackWorld(baos.toByteArray(), targetDir)

                    if (isBackup) {
                        latestBackupWorldId = cleanWorldId
                        SwapCraftMod.LOG.info("Saved anti-Alt+F4 backup snapshot {}", cleanWorldId)
                        return@submit
                    }

                    val port = SwapCraftConfig.settings.preferredPort

                    showProgress(I18n.get("swapcraft.progress.boot_title"), I18n.get("swapcraft.progress.boot_detail"), 0.92)
                    val prewarmedInvite = runCatching {
                        HoplineClient.prewarmHost(
                            worldName = cleanWorldId,
                            worldDir = targetDir,
                            port = port,
                        ).get(6L, TimeUnit.SECONDS)
                    }.getOrNull()?.takeIf { InviteFields.isInvite(it) }
                    val targetHost = prewarmedInvite ?: detectLocalIpv4()
                    SwapCraftMod.LOG.info("Prewarmed handoff target (hoplineInvite={})", InviteFields.isInvite(targetHost))

                    showProgress(I18n.get("swapcraft.progress.boot_title"), I18n.get("swapcraft.progress.boot_detail"), 0.95)
                    pendingPublishAfterLoad = true
                    val sentFuture = CompletableFuture<Unit>()
                    mc.execute {
                        try {
                            sendReady(
                                HandoffReadyPayload(
                                    phase = HandoffReadyPayload.PHASE_WORLD_READY,
                                    accepted = true,
                                    targetHost = targetHost,
                                    targetPort = port,
                                )
                            )
                            sentFuture.complete(Unit)
                        } catch (t: Throwable) {
                            sentFuture.completeExceptionally(t)
                        }
                    }
                    sentFuture.get()
                    // Allow Netty time to flush PHASE_WORLD_READY before closing the old connection.
                    Thread.sleep(500L)

                    val leaveFuture = CompletableFuture<Unit>()
                    mc.execute {
                        val prog = activeProgressScreen ?: HandoffProgressScreen()
                        mc.leaveWorld(prog)
                        leaveFuture.complete(Unit)
                    }
                    leaveFuture.get()
                    Thread.sleep(150L)
                    mc.execute {
                        val prog = activeProgressScreen ?: HandoffProgressScreen()
                        mc.openLocalWorld(cleanWorldId, prog) {}
                    }
                } catch (t: Throwable) {
                    SwapCraftMod.LOG.error("Failed to unpack incoming world", t)
                    cancelHandoff()
                }
            }
        }
    }

    fun onTransferringNotice(newHostName: String) {
        showProgress(
            I18n.get("swapcraft.progress.transferring_title"),
            I18n.get("swapcraft.progress.transferring_detail", newHostName),
            0.5,
        )
    }

    fun onLocalServerStarted(server: MinecraftServer) {
        val integrated = server as? IntegratedServer ?: return
        if (!pendingPublishAfterLoad) {
            val code = WorldCodeStore.getOrCreate(server.getWorldPath(LevelResource.ROOT))
            PresenceClient.checkWorldSessionAsync(code) { session ->
                val mc = Minecraft.getInstance()
                mc.execute {
                    mc.show(ActiveSessionPromptScreen(mc.currentScreen, session))
                }
            }
            return
        }
        pendingPublishAfterLoad = false
        val port = SwapCraftConfig.settings.preferredPort
        //? if >=1.20.5 {
        val allowCheats = SwapCraftConfig.settings.allowCheatsOnHost || integrated.worldData.isAllowCommands
        //?} else {
        /*val allowCheats = SwapCraftConfig.settings.allowCheatsOnHost || integrated.worldData.allowCommands*/
        //?}
        server.execute {
            publishLan(integrated, integrated.defaultGameType, allowCheats, port)
            runCatching { HoplineClient.adoptPrewarmedHost(integrated, port) }
                .onFailure { SwapCraftMod.LOG.warn("adoptPrewarmedHost failed: {}", it.message) }
        }
        activeProgressScreen = null
    }

    fun maybeSendPeriodicBackup(server: MinecraftServer) {
        val intervalMin = SwapCraftConfig.settings.backupIntervalMinutes
        if (intervalMin <= 0 || handoffInProgress.get()) return
        val now = System.currentTimeMillis()
        if (now - lastBackupSentAtMs < intervalMin * 60_000L) return
        val bestPeer = peerEntries().maxByOrNull { it.score } ?: return
        val targetPlayer = server.playerList.getPlayer(bestPeer.uuid) ?: return
        if (!backupInProgress.compareAndSet(false, true)) return
        lastBackupSentAtMs = now

        val worldDir = server.getWorldPath(LevelResource.ROOT)
        val saveFuture = CompletableFuture<Unit>()
        server.execute {
            server.saveAllChunks(false, true, true)
            saveFuture.complete(Unit)
        }
        ioExecutor.submit {
            try {
                saveFuture.get()
                val packed = WorldSnapshotSync.packWorld(worldDir)
                val chunks = WorldSnapshotSync.chunkArchive(packed.archiveBytes)
                val transferId = "bk_" + UUID.randomUUID().toString().take(6)
                val worldId = "${BACKUP_PREFIX}swapcraft_backup"
                chunks.forEachIndexed { idx, bytes ->
                    server.execute {
                        if (!targetPlayer.hasDisconnected()) {
                            sendWorldChunk(targetPlayer, WorldChunkPayload(transferId, worldId, idx, chunks.size, bytes))
                        }
                    }
                }
            } catch (t: Throwable) {
                SwapCraftMod.LOG.warn("Periodic backup sync failed: {}", t.message)
            } finally {
                backupInProgress.set(false)
            }
        }
    }

    fun resumeFromLatestBackup(): Boolean {
        val worldId = latestBackupWorldId ?: return false
        latestBackupWorldId = null
        val mc = Minecraft.getInstance()
        pendingPublishAfterLoad = true
        mc.execute {
            val prog = HandoffProgressScreen(
                I18n.get("swapcraft.progress.boot_title"),
                I18n.get("swapcraft.progress.boot_detail"),
                0.95,
            )
            mc.openLocalWorld(worldId, prog) {}
        }
        return true
    }

    private fun showProgress(title: String, detail: String, progress: Double) {
        val mc = Minecraft.getInstance()
        mc.execute {
            val screen = activeProgressScreen ?: HandoffProgressScreen().also { activeProgressScreen = it }
            screen.stageTitle = title
            screen.stageDetail = detail
            screen.progress = progress
            if (mc.currentScreen !== screen) {
                mc.show(screen)
            }
        }
    }

    private fun detectLocalIpv4(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull() ?: "127.0.0.1"
    }

    fun clearPlayer(uuid: UUID) {
        latestGuestMetrics.remove(uuid)
        peerFriendIds.remove(uuid)
        declinedByPlayer.remove(uuid)
        evaluatedJoinPeers.remove(uuid)
        if (handoffInProgress.get() && handoffTargetUuid == uuid) {
            SwapCraftMod.LOG.warn("Target player {} disconnected during handoff; cancelling.", uuid)
            cancelHandoff()
        }
    }
}
