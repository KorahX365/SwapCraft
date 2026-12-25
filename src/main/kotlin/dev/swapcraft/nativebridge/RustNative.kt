package dev.swapcraft.nativebridge

import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

internal object RustNative {
    @Volatile
    var isAvailable: Boolean = false
        private set

    init {
        isAvailable = tryLoad()
    }

    private fun tryLoad(): Boolean {
        val os = System.getProperty("os.name", "").lowercase(Locale.ROOT)
        val arch = System.getProperty("os.arch", "").lowercase(Locale.ROOT)
        if (!arch.contains("64") || arch.contains("aarch") || arch.contains("arm")) {
            return false
        }
        val (resourcePath, suffix) = when {
            os.contains("win") -> "/natives/win64/swapcraft_native.dll" to ".dll"
            os.contains("linux") -> "/natives/linux64/libswapcraft_native.so" to ".so"
            else -> return false
        }
        return try {
            val stream = RustNative::class.java.getResourceAsStream(resourcePath) ?: return false
            val tmp = Files.createTempFile("swapcraft_native_", suffix)
            tmp.toFile().deleteOnExit()
            stream.use { Files.copy(it, tmp, StandardCopyOption.REPLACE_EXISTING) }
            System.load(tmp.toAbsolutePath().toString())
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    external fun deflateRaw(input: ByteArray): ByteArray?

    @JvmStatic
    external fun inflateRaw(input: ByteArray, expectedLen: Int): ByteArray?

    @JvmStatic
    external fun sha256Hex(input: ByteArray): String?
}
