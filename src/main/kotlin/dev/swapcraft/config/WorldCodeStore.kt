package dev.swapcraft.config

import com.google.gson.GsonBuilder
import net.minecraft.client.Minecraft
import net.minecraft.world.level.storage.LevelResource
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom

private data class WorldMeta(var worldCode: String = "")

object WorldCodeStore {
    private const val FILE_NAME = "swapcraft_world.json"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val rng = SecureRandom()
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun generateCode(): String {
        val chars = CharArray(8) { ALPHABET[rng.nextInt(ALPHABET.length)] }
        return "SWP-${String(chars, 0, 4)}-${String(chars, 4, 4)}"
    }

    fun getOrCreate(worldDir: Path): String {
        val file = worldDir.resolve(FILE_NAME)
        val existing = runCatching {
            if (Files.exists(file)) gson.fromJson(Files.readString(file), WorldMeta::class.java)?.worldCode else null
        }.getOrNull()?.trim().orEmpty()
        if (existing.isNotEmpty()) return existing
        return setWorldCode(worldDir, generateCode())
    }

    fun setWorldCode(worldDir: Path, rawCode: String): String {
        val clean = rawCode.trim().take(32).ifEmpty { generateCode() }
        val file = worldDir.resolve(FILE_NAME)
        runCatching {
            Files.createDirectories(file.parent)
            Files.writeString(file, gson.toJson(WorldMeta(worldCode = clean)))
        }
        return clean
    }

    fun currentWorldDir(): Path? =
        Minecraft.getInstance().singleplayerServer?.getWorldPath(LevelResource.ROOT)

    fun currentWorldCode(): String? {
        val dir = currentWorldDir() ?: return null
        return getOrCreate(dir)
    }
}
