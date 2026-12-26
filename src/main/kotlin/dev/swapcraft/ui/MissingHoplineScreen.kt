package dev.swapcraft.ui

import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import java.awt.Desktop
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.concurrent.thread

class MissingHoplineScreen(
    private val parent: Screen?,
) : BedrockScreen(Component.literal("SwapCraft — Falta Hopline")) {

    @Volatile
    private var statusLine: String = I18n.get("swapcraft.missing.subtitle")

    @Volatile
    private var progress: Double = -1.0

    @Volatile
    private var installedReadyRestart: Boolean = false

    @Volatile
    private var installing: Boolean = false

    private var installBtn: Button? = null

    override fun init() {
        val cardW = 340.coerceAtMost(width - 24)
        val x = (width - cardW) / 2
        val y = (height - 170) / 2
        val btnY = y + 132

        if (installedReadyRestart) {
            addRenderableWidget(
                Button.builder(Component.translatable("swapcraft.missing.btn.restart")) {
                    Minecraft.getInstance().stop()
                }.bounds(x + 16, btnY, cardW - 32, 20).build()
            )
            return
        }

        installBtn = addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.missing.btn.install")) {
                startInstall()
            }.bounds(x + 14, btnY, 152, 20).build()
        )
        installBtn?.active = !installing

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.missing.btn.curseforge")) {
                openUrl("https://github.com/KorahX365/hopline/releases")
            }.bounds(x + 172, btnY, 82, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("swapcraft.missing.btn.later")) {
                onClose()
            }.bounds(x + 260, btnY, cardW - 274, 20).build()
        )
    }

    private fun openUrl(url: String) {
        thread(name = "SwapCraft-OpenUrl", isDaemon = true) {
            runCatching {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI.create(url))
                    return@thread
                }
            }
            val os = System.getProperty("os.name", "").lowercase()
            runCatching {
                when {
                    os.contains("win") -> ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start()
                    os.contains("mac") -> ProcessBuilder("open", url).start()
                    else -> ProcessBuilder("xdg-open", url).start()
                }
            }
        }
    }

    private fun startInstall() {
        if (installing) return
        installing = true
        installBtn?.active = false
        progress = 0.08
        statusLine = I18n.get("swapcraft.missing.searching")

        thread(name = "SwapCraft-Hopline-Install", isDaemon = true) {
            try {
                val mcVer = FabricLoader.getInstance()
                    .getModContainer("minecraft")
                    .map { it.metadata.version.friendlyString }
                    .orElse("26.4.1")

                val client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.ALWAYS)
                    .build()

                val repos = listOf("KorahX365/hopline", "Gnevoo/hopline")
                var respBody: String? = null
                var lastStatus = 0
                for (repo in repos) {
                    val req = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/$repo/releases/latest"))
                        .header("User-Agent", "SwapCraft/1.1")
                        .GET()
                        .build()
                    val resp = client.send(req, HttpResponse.BodyHandlers.ofString())
                    lastStatus = resp.statusCode()
                    if (lastStatus == 200) {
                        respBody = resp.body()
                        break
                    }
                }
                if (respBody == null) error("GitHub HTTP $lastStatus")

                val json = JsonParser.parseString(respBody).asJsonObject
                val assets = json.getAsJsonArray("assets")
                val prefix = "hopline-fabric-$mcVer-"
                var downloadUrl: String? = null
                var fileName: String? = null
                for (el in assets) {
                    val obj = el.asJsonObject
                    val name = obj.get("name").asString
                    if (name.startsWith(prefix) && name.endsWith(".jar") && !name.contains("sources")) {
                        downloadUrl = obj.get("browser_download_url").asString
                        fileName = name
                        break
                    }
                }
                if (downloadUrl == null || fileName == null) {
                    error("No se encontró Hopline para MC $mcVer")
                }

                progress = 0.35
                statusLine = I18n.get("swapcraft.missing.downloading", fileName)

                val dlReq = HttpRequest.newBuilder(URI.create(downloadUrl))
                    .header("User-Agent", "SwapCraft/1.0")
                    .GET()
                    .build()

                val modsDir = FabricLoader.getInstance().gameDir.resolve("mods")
                Files.createDirectories(modsDir)
                val tmp = modsDir.resolve("$fileName.tmp")
                val dest = modsDir.resolve(fileName)

                val dlResp = client.send(dlReq, HttpResponse.BodyHandlers.ofFile(tmp))
                if (dlResp.statusCode() != 200) error("Descarga fallida (${dlResp.statusCode()})")

                progress = 0.9
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING)
                progress = 1.0
                statusLine = I18n.get("swapcraft.missing.installed")
                installedReadyRestart = true
                installing = false

                Minecraft.getInstance().execute {
                    clearWidgets()
                    init()
                }
            } catch (t: Throwable) {
                installing = false
                progress = -1.0
                statusLine = I18n.get("swapcraft.missing.error", t.message ?: "error")
                Minecraft.getInstance().execute {
                    installBtn?.active = true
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

        val cardW = 340.coerceAtMost(width - 24)
        val cardH = 170
        val x = (width - cardW) / 2
        val y = (height - cardH) / 2

        BedrockTheme.drawCard(guiGraphics, x, y, cardW, cardH, accentTop = true)
        BedrockTheme.drawCenteredText(guiGraphics, font, I18n.get("swapcraft.hub.title"), width / 2, y + 14, BedrockTheme.ACCENT)
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            I18n.get("swapcraft.missing.title"),
            width / 2,
            y + 34,
            BedrockTheme.TEXT,
        )
        BedrockTheme.drawCenteredText(
            guiGraphics,
            font,
            statusLine,
            width / 2,
            y + 54,
            if (installedReadyRestart) BedrockTheme.ACCENT else BedrockTheme.MUTED,
        )

        if (progress >= 0.0) {
            BedrockTheme.drawProgressBar(guiGraphics, x + 28, y + 82, cardW - 56, 8, progress, BedrockTheme.CYAN)
        } else {
            BedrockTheme.drawCenteredText(
                guiGraphics,
                font,
                I18n.get("swapcraft.missing.hint"),
                width / 2,
                y + 82,
                BedrockTheme.CYAN,
            )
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
        val mc = Minecraft.getInstance()
        //? if >=26.2 {
        mc.gui.setScreen(parent)
        //?} else {
        /*mc.setScreen(parent)*/
        //?}
    }
}
