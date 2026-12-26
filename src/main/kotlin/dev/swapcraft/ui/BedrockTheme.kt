package dev.swapcraft.ui

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

abstract class BedrockScreen(title: Component) : Screen(title) {
    //? if >=26.4 {
    override fun extractBackground(guiGraphics: GuiGraphicsExtractor) {
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
    }
    //?} else if >=26.1 {
    /*override fun extractBackground(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
    }*/
    //?} else if >=1.20.5 {
    /*override fun renderBackground(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
    }*/
    //?} else {
    /*override fun renderBackground(guiGraphics: GuiGraphicsExtractor) {
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
    }*/
    //?}
}

object BedrockTheme {
    const val BACKDROP = 0xB80B0F17.toInt()
    const val PANEL_BG = 0xEE181D26.toInt()
    const val CARD_BG = 0xEE212834.toInt()
    const val CARD_BORDER = 0xFF334155.toInt()
    const val ACCENT = 0xFF10B981.toInt()
    const val ACCENT_SOFT = 0x3310B981
    const val CYAN = 0xFF38BDF8.toInt()
    const val AMBER = 0xFFFBBF24.toInt()
    const val RED = 0xFFF87171.toInt()
    const val TEXT = 0xFFF8FAFC.toInt()
    const val MUTED = 0xFF94A3B8.toInt()
    const val BAR_TRACK = 0xFF0F172A.toInt()

    fun drawCard(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, accentTop: Boolean = false) {
        g.fill(x, y, x + w, y + h, CARD_BG)
        g.outline(x, y, w, h, CARD_BORDER)
        if (accentTop) {
            g.fill(x + 1, y + 1, x + w - 1, y + 3, ACCENT)
        }
    }

    fun drawPill(g: GuiGraphicsExtractor, font: Font, text: String, x: Int, y: Int, bgColor: Int, fgColor: Int) {
        val tw = font.width(text)
        val pw = tw + 12
        g.fill(x, y, x + pw, y + 14, bgColor)
        g.outline(x, y, pw, 14, fgColor)
        g.text(font, text, x + 6, y + 3, fgColor)
    }

    fun drawProgressBar(
        g: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        fraction: Double,
        barColor: Int,
    ) {
        val clamped = fraction.coerceIn(0.0, 1.0)
        g.fill(x, y, x + w, y + h, BAR_TRACK)
        g.outline(x, y, w, h, CARD_BORDER)
        val fillW = ((w - 2) * clamped).toInt().coerceAtLeast(if (clamped > 0.0) 2 else 0)
        if (fillW > 0) {
            g.fill(x + 1, y + 1, x + 1 + fillW, y + h - 1, barColor)
        }
    }

    fun cpuColor(cpuPercent: Double): Int = when {
        cpuPercent < 45.0 -> ACCENT
        cpuPercent < 70.0 -> AMBER
        else -> RED
    }

    fun drawCenteredText(g: GuiGraphicsExtractor, font: Font, text: String, cx: Int, y: Int, color: Int) {
        //? if >=26.1 {
        g.centeredText(font, Component.literal(text), cx, y, color)
        //?} else {
        /*g.drawCenteredString(font, Component.literal(text), cx, y, color)*/
        //?}
    }
}
