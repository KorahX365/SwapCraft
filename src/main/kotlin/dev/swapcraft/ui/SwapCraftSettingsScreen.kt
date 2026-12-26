package dev.swapcraft.ui

import dev.hopline.compat.show
import dev.swapcraft.config.SwapCraftConfig
import dev.swapcraft.config.WorldCodeStore
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class SwapCraftSettingsScreen(
    private val parent: Screen?,
) : BedrockScreen(Component.literal("SwapCraft Settings")) {

    private var portBox: EditBox? = null
    private var worldCodeBox: EditBox? = null
    private val backupOptions = listOf(0, 1, 2, 3, 5)

    override fun init() {
        val cardW = 360.coerceAtMost(width - 24)
        val x = (width - cardW) / 2
        val y = (height - 252) / 2
        val halfW = (cardW - 30) / 2
        val leftX = x + 12
        val rightX = x + 18 + halfW
        val s = SwapCraftConfig.settings

        addRenderableWidget(
            Button.builder(toggleLabel("swapcraft.settings.auto", s.autoSwapEnabled)) { btn ->
                s.autoSwapEnabled = !s.autoSwapEnabled
                SwapCraftConfig.save(s)
                btn.message = toggleLabel("swapcraft.settings.auto", s.autoSwapEnabled)
            }.bounds(leftX, y + 36, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(joinModeLabel(s.autoSwapOnJoinOnly)) { btn ->
                s.autoSwapOnJoinOnly = !s.autoSwapOnJoinOnly
                SwapCraftConfig.save(s)
                btn.message = joinModeLabel(s.autoSwapOnJoinOnly)
            }.bounds(rightX, y + 36, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(toggleLabel("swapcraft.settings.busy", s.askWhenBusy)) { btn ->
                s.askWhenBusy = !s.askWhenBusy
                SwapCraftConfig.save(s)
                btn.message = toggleLabel("swapcraft.settings.busy", s.askWhenBusy)
            }.bounds(leftX, y + 62, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(toggleLabel("swapcraft.settings.cheats", s.allowCheatsOnHost)) { btn ->
                s.allowCheatsOnHost = !s.allowCheatsOnHost
                SwapCraftConfig.save(s)
                btn.message = toggleLabel("swapcraft.settings.cheats", s.allowCheatsOnHost)
            }.bounds(rightX, y + 62, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(toggleLabel("swapcraft.settings.stats", s.telemetryEnabled)) { btn ->
                s.telemetryEnabled = !s.telemetryEnabled
                SwapCraftConfig.save(s)
                btn.message = toggleLabel("swapcraft.settings.stats", s.telemetryEnabled)
            }.bounds(leftX, y + 88, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(backupLabel(s.backupIntervalMinutes)) { btn ->
                val idx = backupOptions.indexOf(s.backupIntervalMinutes)
                s.backupIntervalMinutes = backupOptions[(idx + 1) % backupOptions.size]
                SwapCraftConfig.save(s)
                btn.message = backupLabel(s.backupIntervalMinutes)
            }.bounds(rightX, y + 88, halfW, 20).build()
        )

        portBox = EditBox(font, leftX, y + 132, halfW, 18, Component.literal("Port")).apply {
            setMaxLength(5)
            value = s.preferredPort.toString()
            addRenderableWidget(this)
        }

        val worldDir = WorldCodeStore.currentWorldDir()
        worldCodeBox = EditBox(font, leftX, y + 174, cardW - 106, 18, Component.literal("World Code")).apply {
            setMaxLength(32)
            value = if (worldDir != null) WorldCodeStore.getOrCreate(worldDir) else "-"
            setEditable(worldDir != null)
            addRenderableWidget(this)
        }

        val randBtn = addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.settings.randomize")) {
                worldCodeBox?.value = WorldCodeStore.generateCode()
            }.bounds(x + cardW - 88, y + 173, 76, 20).build()
        )
        randBtn.active = worldDir != null

        addRenderableWidget(
            Button.builder(toggleLabel("swapcraft.settings.share_friends", s.shareWorldWithFriends)) { btn ->
                s.shareWorldWithFriends = !s.shareWorldWithFriends
                SwapCraftConfig.save(s)
                btn.message = toggleLabel("swapcraft.settings.share_friends", s.shareWorldWithFriends)
            }.bounds(leftX, y + 220, halfW, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.settings.save_back")) {
                saveInputs()
                minecraft?.show(parent)
            }.bounds(x + cardW - 108, y + 220, 96, 20).build()
        )
    }

    private fun saveInputs() {
        val s = SwapCraftConfig.settings
        val parsedPort = portBox?.value?.trim()?.toIntOrNull()
        if (parsedPort != null && parsedPort in 1024..65535) {
            s.preferredPort = parsedPort
        }
        SwapCraftConfig.save(s)

        val worldDir = WorldCodeStore.currentWorldDir()
        val code = worldCodeBox?.value
        if (worldDir != null && !code.isNullOrBlank()) {
            WorldCodeStore.setWorldCode(worldDir, code)
        }
    }

    private fun toggleLabel(key: String, enabled: Boolean): Component =
        Component.translatable(key, I18n.get(if (enabled) "swapcraft.settings.on" else "swapcraft.settings.off"))

    private fun joinModeLabel(joinOnly: Boolean): Component =
        Component.translatable(if (joinOnly) "swapcraft.settings.join_only" else "swapcraft.settings.continuous")

    private fun backupLabel(minutes: Int): Component =
        if (minutes <= 0) Component.translatable("swapcraft.settings.backup_off")
        else Component.translatable("swapcraft.settings.backup_min", minutes)

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
        val cardW = 360.coerceAtMost(width - 24)
        val cardH = 252
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        guiGraphics.fill(x, y, x + cardW, y + cardH, BedrockTheme.PANEL_BG)
        guiGraphics.outline(x, y, cardW, cardH, BedrockTheme.CARD_BORDER)
        guiGraphics.fill(x + 1, y + 1, x + cardW - 1, y + 3, BedrockTheme.ACCENT)

        guiGraphics.text(font, I18n.get("swapcraft.settings.title"), x + 14, y + 12, BedrockTheme.TEXT)
        guiGraphics.text(font, I18n.get("swapcraft.settings.port_label"), x + 12, y + 118, BedrockTheme.MUTED)
        guiGraphics.text(font, I18n.get("swapcraft.settings.world_code_label"), x + 12, y + 160, BedrockTheme.MUTED)

        //? if >=26.4 {
        super.extractRenderState(guiGraphics)
        //?} else if >=26.1 {
        /*super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)*/
        //?} else {
        /*super.render(guiGraphics, mouseX, mouseY, partialTick)*/
        //?}
    }

    override fun onClose() {
        saveInputs()
        minecraft?.show(parent)
    }
}
