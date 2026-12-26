package dev.swapcraft.ui

import dev.hopline.compat.currentScreen
import dev.hopline.compat.show
import dev.swapcraft.friends.FriendsStore
import dev.swapcraft.friends.OnlineFriendStatus
import dev.swapcraft.friends.PresenceClient
import dev.swapcraft.handoff.HandoffCoordinator
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component

class SwapCraftFriendsScreen(
    private val parent: Screen?,
) : Screen(Component.literal("SwapCraft Friends")) {

    private var codeBox: EditBox? = null
    private var statusNotice: String? = null
    private var onlineMap: Map<String, OnlineFriendStatus> = emptyMap()
    private var friendPage: Int = 0

    override fun init() {
        val cardW = 380.coerceAtMost(width - 24)
        val cardH = 264
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.friends.copy_code")) {
                Minecraft.getInstance().keyboardHandler.clipboard = FriendsStore.myFriendId()
                statusNotice = I18n.get("swapcraft.friends.copied")
            }.bounds(x + cardW - 92, y + 32, 80, 18).build()
        )

        codeBox = EditBox(font, x + 12, y + 58, cardW - 108, 18, Component.literal("Friend Code")).apply {
            setMaxLength(64)
            addRenderableWidget(this)
        }

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.friends.add")) {
                val raw = codeBox?.value?.trim().orEmpty()
                if (FriendsStore.addFriend(raw, raw.take(8))) {
                    codeBox?.value = ""
                    statusNotice = I18n.get("swapcraft.friends.added")
                    refreshOnline()
                } else {
                    statusNotice = I18n.get("swapcraft.friends.invalid")
                }
            }.bounds(x + cardW - 92, y + 57, 80, 20).build()
        )

        val allFriends = FriendsStore.listFriends()
        val maxPage = ((allFriends.size - 1).coerceAtLeast(0)) / 5
        if (friendPage > maxPage) friendPage = maxPage
        val friends = allFriends.drop(friendPage * 5).take(5)
        friends.forEachIndexed { idx, friend ->
            val rowY = y + 92 + idx * 25
            val online = onlineMap[friend.friendId]
            val canJoin = online != null &&
                online.joinTarget.isNotBlank() &&
                (online.mode == "friends_world" || online.mode == "public_server") &&
                PresenceClient.isVersionCompatible(online.mcVersion)

            val joinLabel = when {
                online == null -> Component.translatable("swapcraft.friends.offline_btn")
                !PresenceClient.isVersionCompatible(online.mcVersion) ->
                    Component.literal("MC ${online.mcVersion}")
                else -> Component.translatable("swapcraft.friends.join")
            }

            val joinBtn = addRenderableWidget(
                Button.builder(joinLabel) {
                    if (online != null && canJoin) {
                        HandoffCoordinator.reconnectClient(online.joinTarget, 25565)
                    }
                }.bounds(x + cardW - 108, rowY, 72, 18).build()
            )
            joinBtn.active = canJoin

            addRenderableWidget(
                Button.builder(Component.literal("X")) {
                    FriendsStore.removeFriend(friend.friendId)
                    rebuildWidgets()
                }.bounds(x + cardW - 32, rowY, 20, 18).build()
            )
        }

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.friends.refresh")) {
                refreshOnline()
            }.bounds(x + 12, y + cardH - 30, 86, 20).build()
        )

        if (allFriends.size > 5) {
            addRenderableWidget(
                Button.builder(Component.literal("<")) {
                    if (friendPage > 0) {
                        friendPage--
                        rebuildWidgets()
                    }
                }.bounds(x + 106, y + cardH - 30, 22, 20).build()
            ).active = friendPage > 0
            addRenderableWidget(
                Button.builder(Component.literal(">")) {
                    if (friendPage < maxPage) {
                        friendPage++
                        rebuildWidgets()
                    }
                }.bounds(x + 132, y + cardH - 30, 22, 20).build()
            ).active = friendPage < maxPage
        }

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.close")) {
                minecraft?.show(parent)
            }.bounds(x + cardW - 76, y + cardH - 30, 64, 20).build()
        )

        if (onlineMap.isEmpty() && friends.isNotEmpty()) {
            refreshOnline()
        }
    }

    private fun refreshOnline() {
        statusNotice = I18n.get("swapcraft.friends.loading")
        PresenceClient.fetchFriendsStatusAsync { list ->
            val mc = Minecraft.getInstance()
            mc.execute {
                onlineMap = list.associateBy { it.friendId }
                list.forEach { FriendsStore.addFriend(it.friendId, it.playerName) }
                statusNotice = null
                if (mc.currentScreen === this) {
                    rebuildWidgets()
                }
            }
        }
    }

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)
        val cardW = 380.coerceAtMost(width - 24)
        val cardH = 264
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        guiGraphics.fill(x, y, x + cardW, y + cardH, BedrockTheme.PANEL_BG)
        guiGraphics.outline(x, y, cardW, cardH, BedrockTheme.CARD_BORDER)
        guiGraphics.fill(x + 1, y + 1, x + cardW - 1, y + 3, BedrockTheme.ACCENT)

        guiGraphics.text(font, I18n.get("swapcraft.friends.title"), x + 14, y + 12, BedrockTheme.TEXT)
        statusNotice?.let {
            guiGraphics.text(font, it, x + cardW - font.width(it) - 14, y + 12, BedrockTheme.CYAN)
        }

        val myCode = FriendsStore.myFriendId().take(18) + "..."
        guiGraphics.text(font, I18n.get("swapcraft.friends.your_code", myCode), x + 12, y + 36, BedrockTheme.MUTED)

        val allFriends = FriendsStore.listFriends()
        val friends = allFriends.drop(friendPage * 5).take(5)
        if (friends.isEmpty()) {
            guiGraphics.text(font, I18n.get("swapcraft.friends.empty"), x + 14, y + 100, BedrockTheme.MUTED)
        } else {
            friends.forEachIndexed { idx, f ->
                val rowY = y + 92 + idx * 25
                val online = onlineMap[f.friendId]
                val dotColor = if (online != null) BedrockTheme.ACCENT else BedrockTheme.MUTED
                guiGraphics.fill(x + 14, rowY + 5, x + 20, rowY + 11, dotColor)
                val label = if (online != null) {
                    val modeText = when (online.mode) {
                        "friends_world" -> I18n.get("swapcraft.friends.mode.world")
                        "public_server" -> I18n.get("swapcraft.friends.mode.server")
                        "private" -> I18n.get("swapcraft.friends.mode.private")
                        else -> I18n.get("swapcraft.friends.mode.menu")
                    }
                    "${online.playerName} · MC ${online.mcVersion} · $modeText"
                } else {
                    "${f.name} · ${I18n.get("swapcraft.friends.offline")}"
                }
                guiGraphics.text(font, label, x + 26, rowY + 4, if (online != null) BedrockTheme.TEXT else BedrockTheme.MUTED)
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
