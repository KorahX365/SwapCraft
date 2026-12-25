package dev.swapcraft.telemetry

import dev.swapcraft.config.SwapCraftConfig
import net.fabricmc.loader.api.FabricLoader
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.Executors

object TelemetryClient {
    private const val ENDPOINT = "https://swapcraft-telemetry.diegocaravantesmonleon.workers.dev"
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SwapCraft-Telemetry").apply { isDaemon = true }
    }
    private val http: HttpClient by lazy {
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build()
    }

    private fun mcVersion(): String = FabricLoader.getInstance()
        .getModContainer("minecraft")
        .map { it.metadata.version.friendlyString }
        .orElse("unknown")

    fun sendHeartbeat(role: String, playtimeSec: Int) {
        val cfg = SwapCraftConfig.settings
        if (!cfg.telemetryEnabled) return
        val json = """{"install_id":"${cfg.installId}","mc_version":"${mcVersion()}","role":"$role","playtime_sec":$playtimeSec}"""
        postAsync("/v1/heartbeat", json)
    }

    fun sendHandoff(durationMs: Long, archiveKb: Int) {
        val cfg = SwapCraftConfig.settings
        if (!cfg.telemetryEnabled) return
        val json = """{"install_id":"${cfg.installId}","mc_version":"${mcVersion()}","duration_ms":$durationMs,"archive_kb":$archiveKb}"""
        postAsync("/v1/handoff", json)
    }

    private fun postAsync(path: String, jsonBody: String) {
        executor.submit {
            runCatching {
                val req = HttpRequest.newBuilder(URI.create("$ENDPOINT$path"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "SwapCraft/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build()
                http.send(req, HttpResponse.BodyHandlers.discarding())
            }
        }
    }
}
