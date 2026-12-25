package dev.swapcraft.sync

import dev.swapcraft.nativebridge.RustNative
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.io.path.isRegularFile
import kotlin.io.path.relativeTo

object WorldSnapshotSync {
    private const val MAGIC = 0x53575031 // "SWP1"

    data class PackedWorld(
        val archiveBytes: ByteArray,
        val fileCount: Int,
        val rawBytes: Long,
    )

    fun packWorld(worldDir: Path): PackedWorld {
        val files = mutableListOf<Path>()
        Files.walk(worldDir).use { stream ->
            stream.filter { it.isRegularFile() }.forEach { path ->
                val rel = path.relativeTo(worldDir).toString().replace('\\', '/')
                if (rel != "session.lock" && !rel.endsWith(".tmp") && !rel.startsWith("swapcraft_tmp/")) {
                    files.add(path)
                }
            }
        }

        val baos = ByteArrayOutputStream(256 * 1024)
        var totalRaw = 0L
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(files.size)
            for (file in files) {
                val rel = file.relativeTo(worldDir).toString().replace('\\', '/')
                val raw = Files.readAllBytes(file)
                totalRaw += raw.size
                val sha = sha256(raw)
                val compressed = deflate(raw)
                out.writeUTF(rel)
                out.writeInt(raw.size)
                out.writeUTF(sha)
                out.writeInt(compressed.size)
                out.write(compressed)
            }
        }
        return PackedWorld(
            archiveBytes = baos.toByteArray(),
            fileCount = files.size,
            rawBytes = totalRaw,
        )
    }

    fun unpackWorld(archiveBytes: ByteArray, targetDir: Path) {
        Files.createDirectories(targetDir)
        DataInputStream(ByteArrayInputStream(archiveBytes)).use { inp ->
            val magic = inp.readInt()
            require(magic == MAGIC) { "Invalid SwapCraft world archive header" }
            val count = inp.readInt()
            repeat(count) {
                val rel = inp.readUTF()
                require(!rel.contains("..") && !rel.startsWith("/")) { "Unsafe archive path: $rel" }
                val rawSize = inp.readInt()
                val expectedSha = inp.readUTF()
                val compLen = inp.readInt()
                val compBytes = ByteArray(compLen)
                inp.readFully(compBytes)

                val raw = if (rawSize == 0) ByteArray(0) else inflate(compBytes, rawSize)
                val actualSha = sha256(raw)
                require(actualSha == expectedSha) { "Checksum mismatch for $rel" }

                val outPath = targetDir.resolve(rel).normalize()
                require(outPath.startsWith(targetDir.normalize())) { "Path escapes target directory: $rel" }
                Files.createDirectories(outPath.parent)
                Files.write(outPath, raw)
            }
        }
    }

    fun chunkArchive(bytes: ByteArray, chunkSize: Int = 48 * 1024): List<ByteArray> {
        if (bytes.isEmpty()) return listOf(ByteArray(0))
        val chunks = mutableListOf<ByteArray>()
        var offset = 0
        while (offset < bytes.size) {
            val end = (offset + chunkSize).coerceAtMost(bytes.size)
            chunks.add(bytes.copyOfRange(offset, end))
            offset = end
        }
        return chunks
    }

    private fun deflate(input: ByteArray): ByteArray {
        if (input.isEmpty()) return ByteArray(0)
        if (RustNative.isAvailable) {
            RustNative.deflateRaw(input)?.let { return it }
        }
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size / 2 + 64)
        val buf = ByteArray(8192)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) out.write(buf, 0, n)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(input: ByteArray, expectedLen: Int): ByteArray {
        if (expectedLen == 0) return ByteArray(0)
        if (RustNative.isAvailable) {
            RustNative.inflateRaw(input, expectedLen)?.let { return it }
        }
        val inflater = Inflater(true)
        inflater.setInput(input)
        val out = ByteArray(expectedLen)
        var offset = 0
        while (!inflater.finished() && offset < expectedLen) {
            val n = inflater.inflate(out, offset, expectedLen - offset)
            if (n == 0) break
            offset += n
        }
        inflater.end()
        return if (offset == expectedLen) out else out.copyOf(offset)
    }

    private fun sha256(input: ByteArray): String {
        if (RustNative.isAvailable) {
            RustNative.sha256Hex(input)?.let { return it }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
