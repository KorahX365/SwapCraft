package dev.swapcraft.config

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

data class SwapCraftSettings(
    var autoSwapEnabled: Boolean = true,
    var autoSwapOnJoinOnly: Boolean = true,
    var askWhenBusy: Boolean = true,
    var allowCheatsOnHost: Boolean = true,
    var preferredPort: Int = 25565,
    var backupIntervalMinutes: Int = 3,
    var shareWorldWithFriends: Boolean = true,
    var telemetryEnabled: Boolean = true,
    var installId: String = UUID.randomUUID().toString(),
)

object SwapCraftConfig {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val path: Path by lazy {
        FabricLoader.getInstance().configDir.resolve("swapcraft.json")
    }

    @Volatile
    var settings: SwapCraftSettings = load()
        private set

    private fun load(): SwapCraftSettings {
        return try {
            if (Files.exists(path)) {
                val parsed = gson.fromJson(Files.readString(path), SwapCraftSettings::class.java) ?: SwapCraftSettings()
                if (parsed.installId.isBlank()) {
                    parsed.installId = UUID.randomUUID().toString()
                    save(parsed)
                }
                parsed
            } else {
                SwapCraftSettings().also { save(it) }
            }
        } catch (_: Throwable) {
            SwapCraftSettings()
        }
    }

    fun save(updated: SwapCraftSettings = settings) {
        settings = updated
        runCatching {
            Files.createDirectories(path.parent)
            Files.writeString(path, gson.toJson(updated))
        }
    }
}
