package dev.swapcraft

import com.mojang.blaze3d.platform.InputConstants
import dev.swapcraft.bridge.HoplineBridge
import dev.swapcraft.friends.FriendsStore
import dev.swapcraft.friends.PresenceClient
import dev.swapcraft.handoff.HandoffCoordinator
import dev.swapcraft.handoff.HandoffOfferPayload
import dev.swapcraft.handoff.HandoffReadyPayload
import dev.swapcraft.handoff.HandoffTransferringPayload
import dev.swapcraft.handoff.MetricsPayload
import dev.swapcraft.handoff.SwapCraftChannels
import dev.swapcraft.handoff.WorldChunkPayload
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.telemetry.TelemetryClient
import dev.swapcraft.ui.MissingHoplineScreen
import io.netty.buffer.Unpooled
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
//?} else {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper*/
//?}
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.FriendlyByteBuf

object SwapCraftClient : ClientModInitializer {
    private var tickCounter = 0
    private var telemetryTicks = 0
    private var presenceTicks = 0
    private var promptedMissingHopline = false

    //? if >=26.1 {
    private val openHubKey: KeyMapping = KeyMappingHelper.registerKeyMapping(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.KEY_Y,
            KeyMapping.Category.MULTIPLAYER,
        )
    )
    //?} else if >=1.21.11 {
    /*private val openHubKey: KeyMapping = KeyBindingHelper.registerKeyBinding(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_Y,
            KeyMapping.Category.MULTIPLAYER,
        )
    )*/
    //?} else {
    /*private val openHubKey: KeyMapping = KeyBindingHelper.registerKeyBinding(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_Y,
            "key.categories.multiplayer",
        )
    )*/
    //?}

    override fun onInitializeClient() {
        val hasHopline = FabricLoader.getInstance().isModLoaded("hopline")
        if (!hasHopline) {
            ClientTickEvents.END_CLIENT_TICK.register { client ->
                if (!promptedMissingHopline) {
                    //? if >=26.2 {
                    val current = client.gui.screen()
                    if (current is TitleScreen) {
                        promptedMissingHopline = true
                        client.gui.setScreen(MissingHoplineScreen(current))
                    }
                    //?} else {
                    /*val current = client.screen
                    if (current is TitleScreen) {
                        promptedMissingHopline = true
                        client.setScreen(MissingHoplineScreen(current))
                    }*/
                    //?}
                }
            }
            return
        }

        //? if >=1.20.5 {
        ClientPlayNetworking.registerGlobalReceiver(HandoffOfferPayload.TYPE) { payload, _ ->
            HandoffCoordinator.onClientOffer(payload) { ready ->
                ClientPlayNetworking.send(ready)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(WorldChunkPayload.TYPE) { payload, _ ->
            HandoffCoordinator.onWorldChunk(payload) { ready ->
                ClientPlayNetworking.send(ready)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(HandoffTransferringPayload.TYPE) { payload, _ ->
            HandoffCoordinator.onTransferringNotice(payload.newHostName)
        }
        //?} else {
        /*ClientPlayNetworking.registerGlobalReceiver(SwapCraftChannels.HANDOFF_OFFER) { _, _, buf, _ ->
            val payload = HandoffOfferPayload.read(buf)
            HandoffCoordinator.onClientOffer(payload) { ready -> sendReadyLegacy(ready) }
        }

        ClientPlayNetworking.registerGlobalReceiver(SwapCraftChannels.WORLD_CHUNK) { _, _, buf, _ ->
            val payload = WorldChunkPayload.read(buf)
            HandoffCoordinator.onWorldChunk(payload) { ready -> sendReadyLegacy(ready) }
        }

        ClientPlayNetworking.registerGlobalReceiver(SwapCraftChannels.HANDOFF_TRANSFERRING) { _, _, buf, _ ->
            val payload = HandoffTransferringPayload.read(buf)
            HandoffCoordinator.onTransferringNotice(payload.newHostName)
        }

        ClientPlayNetworking.registerGlobalReceiver(SwapCraftChannels.RECONNECT) { client, _, buf, _ ->
            val host = buf.readUtf()
            val port = buf.readInt()
            client.execute { HandoffCoordinator.reconnectClient(host, port) }
        }*/
        //?}

        HoplineBridge.registerStatusSection()

        ClientPlayConnectionEvents.JOIN.register { _, _, client ->
            if (client.hasSingleplayerServer()) return@register
            tickCounter = 0
            sendLocalMetrics()
        }

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (openHubKey.consumeClick()) {
                HoplineBridge.openHub(client)
            }

            presenceTicks++
            if (presenceTicks >= 400) {
                presenceTicks = 0
                PresenceClient.publishPresenceAsync(client)
            }

            if (client.connection != null || client.hasSingleplayerServer()) {
                telemetryTicks++
                if (telemetryTicks >= 6000) { // every 5 minutes
                    telemetryTicks = 0
                    val role = if (client.hasSingleplayerServer()) "host" else "guest"
                    TelemetryClient.sendHeartbeat(role, 300)
                }
            } else {
                telemetryTicks = 0
            }

            if (client.connection == null || client.hasSingleplayerServer()) {
                tickCounter = 0
                return@register
            }
            tickCounter++
            if (tickCounter >= 200) {
                tickCounter = 0
                sendLocalMetrics()
            }
        }
    }

    private fun sendLocalMetrics() {
        val snap = ResourceMonitor.sample()
        val metrics = MetricsPayload(
            score = snap.score,
            isBusy = snap.isBusy,
            cpuLoadPercent = snap.cpuLoadPercent,
            freeMemoryMb = snap.freeMemoryMb,
            friendId = FriendsStore.myFriendId(),
        )
        //? if >=1.20.5 {
        ClientPlayNetworking.send(metrics)
        //?} else {
        /*val buf = FriendlyByteBuf(Unpooled.buffer())
        metrics.write(buf)
        ClientPlayNetworking.send(SwapCraftChannels.METRICS, buf)*/
        //?}
    }

    //? if <1.20.5 {
    /*private fun sendReadyLegacy(ready: HandoffReadyPayload) {
        val buf = FriendlyByteBuf(Unpooled.buffer())
        ready.write(buf)
        ClientPlayNetworking.send(SwapCraftChannels.HANDOFF_READY, buf)
    }*/
    //?}
}
