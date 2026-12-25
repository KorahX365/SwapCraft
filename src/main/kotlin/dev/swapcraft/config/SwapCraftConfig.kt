package dev.swapcraft.config

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

data class SwapCraftSettings(
    var autoSwapEnabled: Boolean = true,
    var askWhenBusy: Boolean = true,
    var preferredPort: Int = 25565,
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
                gson.fromJson(Files.readString(path), SwapCraftSettings::class.java) ?: SwapCraftSettings()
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
