package dev.swapcraft.nativebridge

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class RustNativeTest {
    @Test
    fun `native library roundtrips deflate and sha256 when available`() {
        if (!RustNative.isAvailable) return

        val sample = "SwapCraft-Native-Test-Payload-".repeat(64).toByteArray()
        val compressed = RustNative.deflateRaw(sample)
        assertNotNull(compressed)
        val decompressed = RustNative.inflateRaw(compressed, sample.size)
        assertNotNull(decompressed)
        assertContentEquals(sample, decompressed)

        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(sample)
            .joinToString("") { "%02x".format(it) }
        assertEquals(expectedSha, RustNative.sha256Hex(sample))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            RustNative.sha256Hex("abc".toByteArray()),
        )
    }
}
