package dev.swapcraft.bridge

import dev.hopline.client.status.StatusButton
import dev.hopline.client.status.StatusSectionProvider
import dev.hopline.client.status.StatusSections
import dev.hopline.client.ui.InfoColumns
import dev.hopline.compat.currentScreen
import dev.hopline.compat.show
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.ui.SwapCraftHubScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

object HoplineBridge {
    fun registerStatusSection() {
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
                    StatusButton(Component.translatable("swapcraft.hopline.open_hub")) { screen ->
                        Minecraft.getInstance().show(SwapCraftHubScreen(screen))
                    }
                )
            }
        )
    }

    fun openHub(client: Minecraft) {
        client.show(SwapCraftHubScreen(client.currentScreen))
    }
}
