package dev.swapcraft.ui

import dev.hopline.compat.show
import dev.swapcraft.config.SwapCraftConfig
import dev.swapcraft.config.WorldCodeStore
import dev.swapcraft.friends.FriendsStore
import dev.swapcraft.handoff.HandoffCoordinator
import dev.swapcraft.handoff.ScoreSeries
import dev.swapcraft.metrics.ResourceMonitor
import dev.swapcraft.nativebridge.RustNative
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import kotlin.math.abs

class SwapCraftHubScreen(
    private val parent: Screen?,
) : BedrockScreen(Component.literal("SwapCraft Hub")) {

    private var autoSwapBtn: Button? = null
    private var askBusyBtn: Button? = null
    private var passNotice: String? = null
    private var peerPage: Int = 0

    private val seriesColors = intArrayOf(
        BedrockTheme.ACCENT,
        BedrockTheme.CYAN,
        BedrockTheme.AMBER,
        BedrockTheme.RED,
    )

    override fun init() {
        val cardW = 400.coerceAtMost(width - 24)
        val cardH = 294
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2
        val bottomY = y + cardH - 30
        val listY = y + 34 + 82 + 8

        val mc = Minecraft.getInstance()
        if (mc.hasSingleplayerServer()) {
            val allPeers = HandoffCoordinator.peerEntries()
            val maxPage = ((allPeers.size - 1).coerceAtLeast(0)) / 2
            if (peerPage > maxPage) peerPage = maxPage
            if (allPeers.size > 2) {
                addRenderableWidget(
                    Button.builder(Component.literal("<")) {
                        if (peerPage > 0) {
                            peerPage--
                            rebuildWidgets()
                        }
                    }.bounds(x + cardW - 56, listY + 4, 18, 14).build()
                ).active = peerPage > 0
                addRenderableWidget(
                    Button.builder(Component.literal(">")) {
                        if (peerPage < maxPage) {
                            peerPage++
                            rebuildWidgets()
                        }
                    }.bounds(x + cardW - 34, listY + 4, 18, 14).build()
                ).active = peerPage < maxPage
            }
            val peers = allPeers.drop(peerPage * 2).take(2)
            peers.forEachIndexed { idx, peer ->
                val rowY = listY + 21 + idx * 20
                if (peer.friendId.isNotBlank() && !FriendsStore.isFriend(peer.friendId)) {
                    addRenderableWidget(
                        Button.builder(Component.literal("+")) {
                            if (FriendsStore.addFriend(peer.friendId, peer.name)) {
                                passNotice = I18n.get("swapcraft.hub.friend_added", peer.name)
                                rebuildWidgets()
                            }
                        }.bounds(x + cardW - 156, rowY, 22, 16).build()
                    )
                }
                addRenderableWidget(
                    Button.builder(opLabel(peer.isOp)) { btn ->
                        val next = HandoffCoordinator.togglePlayerOp(peer.uuid)
                        if (next != null) {
                            btn.message = opLabel(next)
                            passNotice = I18n.get(if (next) "swapcraft.hub.op_given" else "swapcraft.hub.op_removed", peer.name)
                        }
                    }.bounds(x + cardW - 130, rowY, 44, 16).build()
                )
                addRenderableWidget(
                    Button.builder(Component.translatable("swapcraft.hub.btn.pass_host")) { btn ->
                        if (HandoffCoordinator.requestManualHandoff(peer.uuid)) {
                            passNotice = I18n.get("swapcraft.hub.pass_sent", peer.name)
                            btn.active = false
                        }
                    }.bounds(x + cardW - 82, rowY, 68, 16).build()
                )
            }
        } else if (mc.connection == null && HandoffCoordinator.latestBackupWorldId != null) {
            addRenderableWidget(
                Button.builder(Component.translatable("swapcraft.hub.btn.resume_backup")) {
                    HandoffCoordinator.resumeFromLatestBackup()
                }.bounds(x + 12, listY + 24, 150, 18).build()
            )
        }

        autoSwapBtn = addRenderableWidget(
            Button.builder(autoSwapLabel()) {
                val s = SwapCraftConfig.settings
                s.autoSwapEnabled = !s.autoSwapEnabled
                SwapCraftConfig.save(s)
                autoSwapBtn?.message = autoSwapLabel()
            }.bounds(x + 12, bottomY, 74, 20).build()
        )

        askBusyBtn = addRenderableWidget(
            Button.builder(askBusyLabel()) {
                val s = SwapCraftConfig.settings
                s.askWhenBusy = !s.askWhenBusy
                SwapCraftConfig.save(s)
                askBusyBtn?.message = askBusyLabel()
            }.bounds(x + 90, bottomY, 84, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.friends")) {
                minecraft?.show(SwapCraftFriendsScreen(this))
            }.bounds(x + 178, bottomY, 64, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.settings")) {
                minecraft?.show(SwapCraftSettingsScreen(this))
            }.bounds(x + 246, bottomY, 66, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.hub.btn.close")) {
                minecraft?.show(parent)
            }.bounds(x + cardW - 64, bottomY, 52, 20).build()
        )
    }

    private fun opLabel(isOp: Boolean): Component = Component.translatable(
        if (isOp) "swapcraft.hub.btn.deop" else "swapcraft.hub.btn.op"
    )

    private fun autoSwapLabel(): Component = Component.translatable(
        if (SwapCraftConfig.settings.autoSwapEnabled) "swapcraft.hub.btn.auto_on" else "swapcraft.hub.btn.auto_off"
    )

    private fun askBusyLabel(): Component = Component.translatable(
        if (SwapCraftConfig.settings.askWhenBusy) "swapcraft.hub.btn.busy_on" else "swapcraft.hub.btn.busy_off"
    )

    //? if >=26.4 {
    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor) {
    //?} else if >=26.1 {
    /*override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?} else {
    /*override fun render(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {*/
    //?}
        guiGraphics.fill(0, 0, width, height, BedrockTheme.BACKDROP)

        val cardW = 400.coerceAtMost(width - 24)
        val cardH = 294
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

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

        val worldCode = WorldCodeStore.currentWorldCode()
        if (worldCode != null) {
            val codeW = font.width(worldCode) + 12
            BedrockTheme.drawPill(guiGraphics, font, worldCode, x + cardW - codeW - 76, y + 9, BedrockTheme.BAR_TRACK, BedrockTheme.CYAN)
        }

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

        // Connected players card
        val listY = cardY + subH + 8
        val listH = 64
        BedrockTheme.drawCard(guiGraphics, x + 12, listY, cardW - 24, listH, accentTop = false)
        val playersHeader = I18n.get("swapcraft.hub.players")
        guiGraphics.text(font, playersHeader, x + 20, listY + 7, BedrockTheme.TEXT)
        passNotice?.let { notice ->
            guiGraphics.text(font, notice, x + 28 + font.width(playersHeader), listY + 7, BedrockTheme.ACCENT)
        }
        val allPeers = HandoffCoordinator.peerEntries()
        val peers = allPeers.drop(peerPage * 2).take(2)
        if (peers.isEmpty()) {
            guiGraphics.text(font, I18n.get("swapcraft.hub.players.none"), x + 20, listY + 24, BedrockTheme.MUTED)
        } else {
            peers.forEachIndexed { idx, peer ->
                val rowY = listY + 24 + idx * 20
                val stateLabel = if (peer.isBusy) I18n.get("swapcraft.hub.status.busy") else I18n.get("swapcraft.hub.status.free")
                guiGraphics.text(font, "${peer.name} (${peer.score.toInt()}) · $stateLabel", x + 20, rowY, BedrockTheme.MUTED)
            }
        }

        // Session score graph card
        val graphY = listY + listH + 8
        val graphH = 60
        BedrockTheme.drawCard(guiGraphics, x + 12, graphY, cardW - 24, graphH, accentTop = false)
        drawScoreGraph(guiGraphics, x + 18, graphY + 6, cardW - 36, graphH - 12, HandoffCoordinator.scoreHistorySnapshot())

        //? if >=26.4 {
        super.extractRenderState(guiGraphics)
        //?} else if >=26.1 {
        /*super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)*/
        //?} else {
        /*super.render(guiGraphics, mouseX, mouseY, partialTick)*/
        //?}
    }

    private fun drawScoreGraph(
        g: GuiGraphicsExtractor,
        gx: Int,
        gy: Int,
        gw: Int,
        gh: Int,
        series: List<ScoreSeries>,
    ) {
        g.text(font, I18n.get("swapcraft.hub.graph_title"), gx, gy, BedrockTheme.TEXT)
        val plotX = gx
        val plotY = gy + 12
        val plotW = gw
        val plotH = gh - 12
        g.fill(plotX, plotY, plotX + plotW, plotY + plotH, BedrockTheme.BAR_TRACK)
        g.outline(plotX, plotY, plotW, plotH, BedrockTheme.CARD_BORDER)

        val allPoints = series.flatMap { it.points }
        if (allPoints.isEmpty()) {
            g.text(font, I18n.get("swapcraft.hub.graph_empty"), plotX + 6, plotY + 12, BedrockTheme.MUTED)
            return
        }

        val minVal = (allPoints.minOrNull() ?: 0.0).coerceAtLeast(0.0)
        val maxVal = ((allPoints.maxOrNull() ?: 100.0) + 10.0).coerceAtLeast(minVal + 20.0)

        var legendX = gx + font.width(I18n.get("swapcraft.hub.graph_title")) + 10
        series.take(4).forEachIndexed { idx, s ->
            val color = seriesColors[idx % seriesColors.size]
            val pts = s.points
            if (pts.size >= 2) {
                for (i in 0 until pts.size - 1) {
                    val x1 = plotX + 4 + (i * (plotW - 8)) / (pts.size - 1).coerceAtLeast(1)
                    val x2 = plotX + 4 + ((i + 1) * (plotW - 8)) / (pts.size - 1).coerceAtLeast(1)
                    val y1 = plotY + plotH - 3 - (((pts[i] - minVal) / (maxVal - minVal)) * (plotH - 6)).toInt()
                    val y2 = plotY + plotH - 3 - (((pts[i + 1] - minVal) / (maxVal - minVal)) * (plotH - 6)).toInt()
                    drawSegment(g, x1, y1, x2, y2, color)
                }
            } else if (pts.size == 1) {
                val py = plotY + plotH - 3 - (((pts[0] - minVal) / (maxVal - minVal)) * (plotH - 6)).toInt()
                g.fill(plotX + 4, py - 1, plotX + 7, py + 2, color)
            }

            val latest = pts.lastOrNull()?.toInt() ?: 0
            val label = "${s.name}:$latest"
            if (legendX + font.width(label) < gx + gw) {
                g.text(font, label, legendX, gy, color)
                legendX += font.width(label) + 8
            }
        }
    }

    private fun drawSegment(g: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, color: Int) {
        val steps = maxOf(abs(x2 - x1), abs(y2 - y1)).coerceAtLeast(1)
        for (step in 0..steps) {
            val px = x1 + ((x2 - x1) * step) / steps
            val py = y1 + ((y2 - y1) * step) / steps
            g.fill(px, py, px + 2, py + 2, color)
        }
    }

    override fun onClose() {
        minecraft?.show(parent)
    }
}
