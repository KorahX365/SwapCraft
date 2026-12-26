package dev.swapcraft.ui

import dev.swapcraft.handoff.HandoffCoordinator
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class HandoffProgressScreen(
    @Volatile var stageTitle: String = I18n.get("swapcraft.progress.default_title"),
    @Volatile var stageDetail: String = I18n.get("swapcraft.progress.default_detail"),
    @Volatile var progress: Double = 0.05,
) : BedrockScreen(Component.translatable("swapcraft.hub.title")) {

    override fun shouldCloseOnEsc(): Boolean = false

    override fun init() {
        val cardW = 320.coerceAtMost(width - 32)
        val cardH = 132
        val y = (height - cardH) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.close")) {
                HandoffCoordinator.cancelHandoff()
            }.bounds((width - 80) / 2, y + 102, 80, 20).build()
        )
    }

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)

        val cardW = 320.coerceAtMost(width - 32)
        val cardH = 132
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        BedrockTheme.drawCard(guiGraphics, x, y, cardW, cardH, accentTop = true)
        BedrockTheme.drawCenteredText(guiGraphics, font, "SwapCraft", width / 2, y + 12, BedrockTheme.ACCENT)
        BedrockTheme.drawCenteredText(guiGraphics, font, stageTitle, width / 2, y + 28, BedrockTheme.TEXT)
        BedrockTheme.drawCenteredText(guiGraphics, font, stageDetail, width / 2, y + 44, BedrockTheme.MUTED)

        val barW = cardW - 44
        val barX = x + 22
        val barY = y + 64
        BedrockTheme.drawProgressBar(guiGraphics, barX, barY, barW, 10, progress, BedrockTheme.ACCENT)

        val pct = "${(progress.coerceIn(0.0, 1.0) * 100).toInt()}%"
        BedrockTheme.drawCenteredText(guiGraphics, font, pct, width / 2, y + 80, BedrockTheme.CYAN)

        //? if >=26.4 {
        super.extractRenderState(guiGraphics)
        //?} else if >=26.1 {
        /*super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)*/
        //?} else {
        /*super.render(guiGraphics, mouseX, mouseY, partialTick)*/
        //?}
    }
}
