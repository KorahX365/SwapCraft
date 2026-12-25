package dev.swapcraft.ui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class HandoffProgressScreen(
    @Volatile var stageTitle: String = I18n.get("swapcraft.progress.default_title"),
    @Volatile var stageDetail: String = I18n.get("swapcraft.progress.default_detail"),
    @Volatile var progress: Double = 0.05,
) : Screen(Component.translatable("swapcraft.hub.title")) {

    override fun shouldCloseOnEsc(): Boolean = false

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)

        val cardW = 320.coerceAtMost(width - 32)
        val cardH = 104
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        BedrockTheme.drawCard(guiGraphics, x, y, cardW, cardH, accentTop = true)
        BedrockTheme.drawCenteredText(guiGraphics, font, "SwapCraft", width / 2, y + 14, BedrockTheme.ACCENT)
        BedrockTheme.drawCenteredText(guiGraphics, font, stageTitle, width / 2, y + 32, BedrockTheme.TEXT)
        BedrockTheme.drawCenteredText(guiGraphics, font, stageDetail, width / 2, y + 48, BedrockTheme.MUTED)

        val barW = cardW - 44
        val barX = x + 22
        val barY = y + 68
        BedrockTheme.drawProgressBar(guiGraphics, barX, barY, barW, 10, progress, BedrockTheme.ACCENT)

        val pct = "${(progress.coerceIn(0.0, 1.0) * 100).toInt()}%"
        BedrockTheme.drawCenteredText(guiGraphics, font, pct, width / 2, y + 84, BedrockTheme.CYAN)
    }
}
