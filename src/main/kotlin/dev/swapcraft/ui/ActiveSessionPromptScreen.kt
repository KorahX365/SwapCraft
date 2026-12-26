package dev.swapcraft.ui

import dev.hopline.compat.show
import dev.swapcraft.friends.ActiveWorldSession
import dev.swapcraft.friends.PresenceClient
import dev.swapcraft.handoff.HandoffCoordinator
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class ActiveSessionPromptScreen(
    private val parent: Screen?,
    private val session: ActiveWorldSession,
) : BedrockScreen(Component.literal("Active World Session")) {

    private val compatible = PresenceClient.isVersionCompatible(session.mcVersion) && session.joinTarget.isNotBlank()

    override fun init() {
        val cardW = 330.coerceAtMost(width - 24)
        val cardH = 144
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2
        val btnW = (cardW - 36) / 2

        val joinBtn = addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.active_session.join")) {
                HandoffCoordinator.reconnectClient(session.joinTarget, 25565)
            }.bounds(x + 14, y + cardH - 34, btnW, 20).build()
        )
        joinBtn.active = compatible

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.active_session.stay")) {
                minecraft?.show(parent)
            }.bounds(x + 22 + btnW, y + cardH - 34, btnW, 20).build()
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
        val cardW = 330.coerceAtMost(width - 24)
        val cardH = 144
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        guiGraphics.fill(x, y, x + cardW, y + cardH, BedrockTheme.PANEL_BG)
        guiGraphics.outline(x, y, cardW, cardH, BedrockTheme.CARD_BORDER)
        guiGraphics.fill(x + 1, y + 1, x + cardW - 1, y + 3, BedrockTheme.CYAN)

        val cx = x + cardW / 2
        BedrockTheme.drawCenteredText(guiGraphics, font, I18n.get("swapcraft.active_session.title"), cx, y + 16, BedrockTheme.CYAN)
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            I18n.get("swapcraft.active_session.detail", session.playerName, session.worldCode, session.mcVersion),
            cx,
            y + 40,
            BedrockTheme.TEXT,
        )
        val sub = if (compatible) {
            I18n.get("swapcraft.active_session.question", session.playerName)
        } else {
            I18n.get("swapcraft.active_session.incompatible", session.mcVersion, PresenceClient.localMcVersion())
        }
        BedrockTheme.drawCenteredText(guiGraphics, font, sub, cx, y + 66, if (compatible) BedrockTheme.MUTED else BedrockTheme.RED)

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
