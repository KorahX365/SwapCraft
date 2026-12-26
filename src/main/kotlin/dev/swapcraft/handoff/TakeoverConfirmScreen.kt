package dev.swapcraft.handoff

import dev.hopline.compat.show
import dev.swapcraft.ui.BedrockScreen
import dev.swapcraft.ui.BedrockTheme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class TakeoverConfirmScreen(
    private val parent: Screen?,
    private val currentHostName: String,
    private val currentHostScore: Double,
    private val localScore: Double,
    private val cpuLoadPercent: Double,
    private val freeRamMb: Long,
    private val isManual: Boolean = false,
    private val onDecision: (accepted: Boolean) -> Unit,
) : BedrockScreen(Component.literal("SwapCraft — Confirmar Relevo")) {

    override fun init() {
        val cardW = 320.coerceAtMost(width - 24)
        val x = (width - cardW) / 2
        val y = (height - 156) / 2
        val buttonY = y + 122

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.confirm.accept")) {
                minecraft?.show(parent)
                onDecision(true)
            }.bounds(x + 16, buttonY, 138, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.confirm.decline")) {
                minecraft?.show(parent)
                onDecision(false)
            }.bounds(x + cardW - 154, buttonY, 138, 20).build()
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

        val cardW = 320.coerceAtMost(width - 24)
        val cardH = 156
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        BedrockTheme.drawCard(guiGraphics, x, y, cardW, cardH, accentTop = true)
        val titleKey = if (isManual) "swapcraft.confirm.manual_title" else "swapcraft.confirm.title"
        BedrockTheme.drawCenteredText(guiGraphics, font, I18n.get(titleKey), width / 2, y + 14, BedrockTheme.TEXT)
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            I18n.get("swapcraft.confirm.comparison", currentHostName, currentHostScore.toInt(), localScore.toInt()),
            width / 2,
            y + 32,
            BedrockTheme.CYAN,
        )

        val detailMsg = if (isManual) {
            I18n.get("swapcraft.confirm.manual_detail", currentHostName)
        } else {
            I18n.get("swapcraft.confirm.busy", cpuLoadPercent.toInt(), freeRamMb)
        }
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            detailMsg,
            width / 2,
            y + 52,
            if (isManual) BedrockTheme.TEXT else BedrockTheme.AMBER,
        )

        val barW = cardW - 48
        BedrockTheme.drawProgressBar(
            guiGraphics,
            x + 24,
            y + 72,
            barW,
            8,
            cpuLoadPercent / 100.0,
            BedrockTheme.cpuColor(cpuLoadPercent),
        )
        val questionKey = if (isManual) "swapcraft.confirm.manual_question" else "swapcraft.confirm.question"
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            I18n.get(questionKey),
            width / 2,
            y + 92,
            BedrockTheme.MUTED,
        )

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
        onDecision(false)
    }
}
