package dev.swapcraft

import dev.swapcraft.handoff.HandoffCoordinator
import dev.swapcraft.handoff.HandoffOfferPayload
import dev.swapcraft.handoff.HandoffReadyPayload
import dev.swapcraft.handoff.HandoffTransferringPayload
import dev.swapcraft.handoff.MetricsPayload
import dev.swapcraft.handoff.SwapCraftChannels
import dev.swapcraft.handoff.WorldChunkPayload
import dev.swapcraft.nativebridge.RustNative
import io.netty.buffer.Unpooled
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
//? if >=1.20.5
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.FriendlyByteBuf
import org.slf4j.LoggerFactory

object SwapCraftMod : ModInitializer {
    const val MOD_ID = "swapcraft"
    val LOG = LoggerFactory.getLogger(MOD_ID)

    override fun onInitialize() {
        val hasHopline = FabricLoader.getInstance().isModLoaded("hopline")
        LOG.info("SwapCraft initializing (RustNative={}, hopline={})", RustNative.isAvailable, hasHopline)
        if (!hasHopline) {
            LOG.warn("Hopline is not installed; SwapCraft networking disabled until Hopline is added.")
            return
        }

        //? if >=1.20.5 {
        PayloadTypeRegistry.serverboundPlay().register(MetricsPayload.TYPE, MetricsPayload.CODEC)
        PayloadTypeRegistry.clientboundPlay().register(HandoffOfferPayload.TYPE, HandoffOfferPayload.CODEC)
        PayloadTypeRegistry.serverboundPlay().register(HandoffReadyPayload.TYPE, HandoffReadyPayload.CODEC)
        PayloadTypeRegistry.clientboundPlay().register(WorldChunkPayload.TYPE, WorldChunkPayload.CODEC)
        PayloadTypeRegistry.clientboundPlay().register(HandoffTransferringPayload.TYPE, HandoffTransferringPayload.CODEC)

        ServerPlayNetworking.registerGlobalReceiver(MetricsPayload.TYPE) { payload, context ->
            val player = context.player()
            val server = context.server()
            HandoffCoordinator.onGuestMetrics(server, player, payload) { target, offer ->
                ServerPlayNetworking.send(target, offer)
            }
        }

        ServerPlayNetworking.registerGlobalReceiver(HandoffReadyPayload.TYPE) { payload, context ->
            HandoffCoordinator.onHandoffReady(context.server(), context.player(), payload)
        }
        //?} else {
        /*ServerPlayNetworking.registerGlobalReceiver(SwapCraftChannels.METRICS) { server, player, _, buf, _ ->
            val payload = MetricsPayload.read(buf)
            HandoffCoordinator.onGuestMetrics(server, player, payload) { target, offer ->
                val out = FriendlyByteBuf(Unpooled.buffer())
                offer.write(out)
                ServerPlayNetworking.send(target, SwapCraftChannels.HANDOFF_OFFER, out)
            }
        }

        ServerPlayNetworking.registerGlobalReceiver(SwapCraftChannels.HANDOFF_READY) { server, player, _, buf, _ ->
            val payload = HandoffReadyPayload.read(buf)
            HandoffCoordinator.onHandoffReady(server, player, payload)
        }*/
        //?}

        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            HandoffCoordinator.clearPlayer(handler.player.uuid)
        }

        ServerLifecycleEvents.SERVER_STARTED.register { server ->
            HandoffCoordinator.onLocalServerStarted(server)
        }

        ServerTickEvents.END_SERVER_TICK.register { server ->
            HandoffCoordinator.maybeSendPeriodicBackup(server)
        }
    }
}
