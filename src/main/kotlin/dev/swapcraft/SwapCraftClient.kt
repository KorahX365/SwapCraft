package dev.swapcraft

import com.mojang.blaze3d.platform.InputConstants
import dev.hopline.client.status.StatusButton
import dev.hopline.client.status.StatusSectionProvider
import dev.hopline.client.status.StatusSections
import dev.hopline.client.ui.InfoColumns
import dev.hopline.compat.currentScreen
import dev.hopline.compat.show
import dev.swapcraft.handoff.HandoffCoordinator
import dev.swapcraft.handoff.HandoffOfferPayload
import dev.swapcraft.handoff.HandoffReadyPayload
import dev.swapcraft.handoff.HandoffTransferringPayload
import dev.swapcraft.handoff.MetricsPayload
import dev.swapcraft.handoff.SwapCraftChannels
import dev.swapcraft.handoff.WorldChunkPayload
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.ui.SwapCraftHubScreen
import io.netty.buffer.Unpooled
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
//?} else {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper*/
//?}
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.Component

object SwapCraftClient : ClientModInitializer {
    private var tickCounter = 0

    //? if >=26.1 {
    private val openHubKey: KeyMapping = KeyMappingHelper.registerKeyMapping(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.KEY_J,
            KeyMapping.Category.MULTIPLAYER,
        )
    )
    //?} else if >=1.21.11 {
    /*private val openHubKey: KeyMapping = KeyBindingHelper.registerKeyBinding(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_J,
            KeyMapping.Category.MULTIPLAYER,
        )
    )*/
    //?} else {
    /*private val openHubKey: KeyMapping = KeyBindingHelper.registerKeyBinding(
        KeyMapping(
            "key.swapcraft.open_hub",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_J,
            "key.categories.multiplayer",
        )
    )*/
    //?}

    override fun onInitializeClient() {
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

        StatusSections.register(
            object : StatusSectionProvider {
                override val id: String = "swapcraft"
                override val order: Int = 50
                override fun title(): Component = Component.literal("SwapCraft")
                override fun draw(cols: InfoColumns) {
                    val snap = ResourceMonitor.sample()
                    cols.item(
                        Component.literal("Tu PC"),
                        "Score ${snap.score.toInt()} (CPU ${snap.cpuLoadPercent.toInt()}%)",
                    )
                }

                override fun buttons(): List<StatusButton> = listOf(
                    StatusButton(Component.literal("Abrir SwapCraft Hub")) { screen ->
                        Minecraft.getInstance().show(SwapCraftHubScreen(screen))
                    }
                )
            }
        )

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (openHubKey.consumeClick()) {
                client.show(SwapCraftHubScreen(client.currentScreen))
            }

            if (client.connection == null || client.hasSingleplayerServer()) {
                tickCounter = 0
                return@register
            }
            tickCounter++
            if (tickCounter >= 200) {
                tickCounter = 0
                val snap = ResourceMonitor.sample()
                val metrics = MetricsPayload(
                    score = snap.score,
                    isBusy = snap.isBusy,
                    cpuLoadPercent = snap.cpuLoadPercent,
                    freeMemoryMb = snap.freeMemoryMb,
                )
                //? if >=1.20.5 {
                ClientPlayNetworking.send(metrics)
                //?} else {
                /*val buf = FriendlyByteBuf(Unpooled.buffer())
                metrics.write(buf)
                ClientPlayNetworking.send(SwapCraftChannels.METRICS, buf)*/
                //?}
            }
        }
    }

    //? if <1.20.5 {
    /*private fun sendReadyLegacy(ready: HandoffReadyPayload) {
        val buf = FriendlyByteBuf(Unpooled.buffer())
        ready.write(buf)
        ClientPlayNetworking.send(SwapCraftChannels.HANDOFF_READY, buf)
    }*/
    //?}
}
