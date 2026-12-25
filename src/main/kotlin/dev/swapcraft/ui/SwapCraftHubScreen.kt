package dev.swapcraft.ui

import dev.hopline.compat.show
import dev.swapcraft.config.SwapCraftConfig
import dev.swapcraft.handoff.HandoffCoordinator
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.nativebridge.RustNative
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class SwapCraftHubScreen(
    private val parent: Screen?,
) : Screen(Component.literal("SwapCraft Hub")) {

    private var autoSwapBtn: Button? = null
    private var askBusyBtn: Button? = null
    private var telemetryBtn: Button? = null
    private var passNotice: String? = null

    override fun init() {
        val cardW = 360.coerceAtMost(width - 24)
        val x = (width - cardW) / 2
        val y = (height - 236) / 2
        val bottomY = y + 204
        val listY = y + 34 + 82 + 10

        val mc = Minecraft.getInstance()
        if (mc.hasSingleplayerServer()) {
            val peers = HandoffCoordinator.peerEntries().take(2)
            peers.forEachIndexed { idx, peer ->
                val rowY = listY + 23 + idx * 21
                addRenderableWidget(
                    Button.builder(Component.translatable("swapcraft.hub.btn.pass_host")) { btn ->
                        if (HandoffCoordinator.requestManualHandoff(peer.uuid)) {
                            passNotice = I18n.get("swapcraft.hub.pass_sent", peer.name)
                            btn.active = false
                        }
                    }.bounds(x + cardW - 94, rowY, 74, 16).build()
                )
            }
        }

        autoSwapBtn = addRenderableWidget(
            Button.builder(autoSwapLabel()) {
                val s = SwapCraftConfig.settings
                s.autoSwapEnabled = !s.autoSwapEnabled
                SwapCraftConfig.save(s)
                autoSwapBtn?.message = autoSwapLabel()
            }.bounds(x + 12, bottomY, 86, 20).build()
        )

        askBusyBtn = addRenderableWidget(
            Button.builder(askBusyLabel()) {
                val s = SwapCraftConfig.settings
                s.askWhenBusy = !s.askWhenBusy
                SwapCraftConfig.save(s)
                askBusyBtn?.message = askBusyLabel()
            }.bounds(x + 102, bottomY, 96, 20).build()
        )

        telemetryBtn = addRenderableWidget(
            Button.builder(telemetryLabel()) {
                val s = SwapCraftConfig.settings
                s.telemetryEnabled = !s.telemetryEnabled
                SwapCraftConfig.save(s)
                telemetryBtn?.message = telemetryLabel()
            }.bounds(x + 202, bottomY, 84, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.close")) {
                minecraft?.show(parent)
            }.bounds(x + cardW - 70, bottomY, 58, 20).build()
        )
    }

    private fun autoSwapLabel(): Component = Component.translatable(
        if (SwapCraftConfig.settings.autoSwapEnabled) "swapcraft.hub.btn.auto_on" else "swapcraft.hub.btn.auto_off"
    )

    private fun askBusyLabel(): Component = Component.translatable(
        if (SwapCraftConfig.settings.askWhenBusy) "swapcraft.hub.btn.busy_on" else "swapcraft.hub.btn.busy_off"
    )

    private fun telemetryLabel(): Component = Component.translatable(
        if (SwapCraftConfig.settings.telemetryEnabled) "swapcraft.hub.btn.stats_on" else "swapcraft.hub.btn.stats_off"
    )

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)

        val cardW = 360.coerceAtMost(width - 24)
        val cardH = 236
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        // Main outer panel
        guiGraphics.fill(x, y, x + cardW, y + cardH, BedrockTheme.PANEL_BG)
        guiGraphics.outline(x, y, cardW, cardH, BedrockTheme.CARD_BORDER)
        guiGraphics.fill(x + 1, y + 1, x + cardW - 1, y + 3, BedrockTheme.ACCENT)

        // Header
        guiGraphics.text(font, I18n.get("swapcraft.hub.title"), x + 14, y + 12, BedrockTheme.TEXT)
        val mc = Minecraft.getInstance()
        val roleText = when {
            mc.hasSingleplayerServer() -> I18n.get("swapcraft.hub.role.host")
            mc.connection != null -> I18n.get("swapcraft.hub.role.guest")
            else -> I18n.get("swapcraft.hub.role.menu")
        }
        val roleColor = if (mc.hasSingleplayerServer()) BedrockTheme.ACCENT else BedrockTheme.CYAN
        BedrockTheme.drawPill(guiGraphics, font, roleText, x + 78, y + 9, BedrockTheme.ACCENT_SOFT, roleColor)

        val nativeText = if (RustNative.isAvailable) "Rust JNI" else "Java"
        val nativeW = font.width(nativeText) + 12
        BedrockTheme.drawPill(guiGraphics, font, nativeText, x + cardW - nativeW - 12, y + 9, BedrockTheme.BAR_TRACK, BedrockTheme.MUTED)

        // Local PC card
        val snap = ResourceMonitor.sample()
        val subW = (cardW - 36) / 2
        val cardY = y + 34
        val subH = 82

        BedrockTheme.drawCard(guiGraphics, x + 12, cardY, subW, subH, accentTop = true)
        guiGraphics.text(font, I18n.get("swapcraft.hub.your_pc"), x + 20, cardY + 10, BedrockTheme.TEXT)
        guiGraphics.text(font, I18n.get("swapcraft.hub.score", snap.score.toInt()), x + subW - 46, cardY + 10, BedrockTheme.ACCENT)

        guiGraphics.text(font, I18n.get("swapcraft.hub.cpu", snap.cpuLoadPercent.toInt()), x + 20, cardY + 28, BedrockTheme.MUTED)
        BedrockTheme.drawProgressBar(
            guiGraphics,
            x + 20,
            cardY + 39,
            subW - 16,
            6,
            snap.cpuLoadPercent / 100.0,
            BedrockTheme.cpuColor(snap.cpuLoadPercent),
        )

        val ramGb = I18n.get("swapcraft.hub.ram_free", String.format("%.1f", snap.freeMemoryMb / 1024.0))
        guiGraphics.text(font, ramGb, x + 20, cardY + 52, BedrockTheme.MUTED)
        val ramRatio = if (snap.totalMemoryMb > 0) snap.freeMemoryMb.toDouble() / snap.totalMemoryMb else 0.5
        BedrockTheme.drawProgressBar(guiGraphics, x + 20, cardY + 63, subW - 16, 6, ramRatio, BedrockTheme.CYAN)

        // Right card: Network / Host status
        val rightX = x + 24 + subW
        BedrockTheme.drawCard(guiGraphics, rightX, cardY, subW, subH, accentTop = false)
        val hostInfo = HandoffCoordinator.currentHostSummary()
        guiGraphics.text(font, I18n.get("swapcraft.hub.current_host"), rightX + 10, cardY + 10, BedrockTheme.TEXT)
        guiGraphics.text(font, hostInfo.name, rightX + 10, cardY + 26, BedrockTheme.CYAN)
        guiGraphics.text(font, I18n.get("swapcraft.hub.score", hostInfo.score.toInt()), rightX + 10, cardY + 40, BedrockTheme.MUTED)
        val statusMsg = I18n.get(if (snap.isBusy) "swapcraft.hub.status.busy" else "swapcraft.hub.status.free")
        val statusColor = if (snap.isBusy) BedrockTheme.AMBER else BedrockTheme.ACCENT
        guiGraphics.text(font, statusMsg, rightX + 10, cardY + 56, statusColor)

        // Candidates summary card
        val listY = cardY + subH + 10
        val listH = 68
        BedrockTheme.drawCard(guiGraphics, x + 12, listY, cardW - 24, listH, accentTop = false)
        guiGraphics.text(font, I18n.get("swapcraft.hub.players"), x + 20, listY + 8, BedrockTheme.TEXT)
        passNotice?.let { notice ->
            guiGraphics.text(font, notice, x + cardW - font.width(notice) - 20, listY + 8, BedrockTheme.ACCENT)
        }
        val peers = HandoffCoordinator.peerEntries().take(2)
        if (peers.isEmpty()) {
            guiGraphics.text(font, I18n.get("swapcraft.hub.players.none"), x + 20, listY + 26, BedrockTheme.MUTED)
        } else {
            peers.forEachIndexed { idx, peer ->
                val rowY = listY + 26 + idx * 21
                val stateLabel = if (peer.isBusy) I18n.get("swapcraft.hub.status.busy") else I18n.get("swapcraft.hub.status.free")
                guiGraphics.text(font, "${peer.name} (${peer.score.toInt()}) · $stateLabel", x + 20, rowY, BedrockTheme.MUTED)
            }
        }

        //? if >=26.4 {
        super.extractRenderState(guiGraphics)
        //?} else if >=26.1 {
        /*super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)*/
        //?} else {
        /*super.render(guiGraphics, mouseX, mouseY, partialTick)*/
        //?}
    }

    override fun onClose() {
        minecraft?.show(parent)
    }
}
