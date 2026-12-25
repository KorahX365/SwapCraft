package dev.swapcraft.sync

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldSnapshotSyncTest {
    @Test
    fun `pack and unpack world roundtrip preserves files and excludes transient files`() {
        val srcDir = createTempDirectory("swapcraft_src_")
        val dstDir = createTempDirectory("swapcraft_dst_")
        try {
            Files.writeString(srcDir.resolve("level.dat"), "fake-level-data")
            Files.createDirectories(srcDir.resolve("region"))
            val regionBytes = ByteArray(4096) { (it % 251).toByte() }
            Files.write(srcDir.resolve("region/r.0.0.mca"), regionBytes)
            Files.write(srcDir.resolve("empty.txt"), ByteArray(0))

            // Should be excluded
            Files.writeString(srcDir.resolve("session.lock"), "locked")
            Files.writeString(srcDir.resolve("region/r.0.0.mca.tmp"), "temp")
            Files.createDirectories(srcDir.resolve("swapcraft_tmp"))
            Files.writeString(srcDir.resolve("swapcraft_tmp/cache.bin"), "ignored")

            val packed = WorldSnapshotSync.packWorld(srcDir)
            assertEquals(3, packed.fileCount)
            assertEquals("fake-level-data".toByteArray().size.toLong() + regionBytes.size, packed.rawBytes)

            WorldSnapshotSync.unpackWorld(packed.archiveBytes, dstDir)

            assertEquals("fake-level-data", Files.readString(dstDir.resolve("level.dat")))
            assertContentEquals(regionBytes, Files.readAllBytes(dstDir.resolve("region/r.0.0.mca")))
            assertContentEquals(ByteArray(0), Files.readAllBytes(dstDir.resolve("empty.txt")))
            assertFalse(Files.exists(dstDir.resolve("session.lock")))
            assertFalse(Files.exists(dstDir.resolve("region/r.0.0.mca.tmp")))
            assertFalse(Files.exists(dstDir.resolve("swapcraft_tmp/cache.bin")))
        } finally {
            srcDir.toFile().deleteRecursively()
            dstDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `unpackWorld rejects invalid magic header`() {
        val dstDir = createTempDirectory("swapcraft_bad_magic_")
        try {
            val bad = ByteArrayOutputStream().apply {
                DataOutputStream(this).use {
                    it.writeInt(0x12345678)
                    it.writeInt(0)
                }
            }.toByteArray()

            assertFailsWith<IllegalArgumentException> {
                WorldSnapshotSync.unpackWorld(bad, dstDir)
            }
        } finally {
            dstDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `unpackWorld rejects path traversal`() {
        val dstDir = createTempDirectory("swapcraft_traversal_")
        try {
            val malicious = ByteArrayOutputStream().apply {
                DataOutputStream(this).use {
                    it.writeInt(0x53575031)
                    it.writeInt(1)
                    it.writeUTF("../evil.txt")
                    it.writeInt(0)
                    it.writeUTF("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                    it.writeInt(0)
                }
            }.toByteArray()

            assertFailsWith<IllegalArgumentException> {
                WorldSnapshotSync.unpackWorld(malicious, dstDir)
            }
        } finally {
            dstDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `unpackWorld rejects checksum mismatch`() {
        val srcDir = createTempDirectory("swapcraft_sha_src_")
        val dstDir = createTempDirectory("swapcraft_sha_dst_")
        try {
            Files.writeString(srcDir.resolve("data.txt"), "hello swapcraft")
            val packed = WorldSnapshotSync.packWorld(srcDir)
            val corrupted = packed.archiveBytes.copyOf()
            corrupted[corrupted.lastIndex] = (corrupted[corrupted.lastIndex].toInt() xor 0xFF).toByte()

            assertFailsWith<Throwable> {
                WorldSnapshotSync.unpackWorld(corrupted, dstDir)
            }
        } finally {
            srcDir.toFile().deleteRecursively()
            dstDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `chunkArchive splits and reassembles cleanly`() {
        val emptyChunks = WorldSnapshotSync.chunkArchive(ByteArray(0), chunkSize = 16)
        assertEquals(1, emptyChunks.size)
        assertEquals(0, emptyChunks[0].size)

        val payload = ByteArray(100) { it.toByte() }
        val chunks = WorldSnapshotSync.chunkArchive(payload, chunkSize = 32)
        assertEquals(4, chunks.size)
        assertEquals(32, chunks[0].size)
        assertEquals(32, chunks[1].size)
        assertEquals(32, chunks[2].size)
        assertEquals(4, chunks[3].size)

        val reassembled = ByteArrayOutputStream().apply {
            chunks.forEach { write(it) }
        }.toByteArray()
        assertTrue(payload.contentEquals(reassembled))
    }
}
