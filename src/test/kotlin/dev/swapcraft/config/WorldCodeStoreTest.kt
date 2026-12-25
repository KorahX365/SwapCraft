package dev.swapcraft.config

import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorldCodeStoreTest {
    @Test
    fun `getOrCreate persists world code and setWorldCode updates it`() {
        val dir = createTempDirectory("swapcraft_worldcode_")
        try {
            val first = WorldCodeStore.getOrCreate(dir)
            assertTrue(first.startsWith("SWP-"))
            assertEquals(first, WorldCodeStore.getOrCreate(dir))

            val updated = WorldCodeStore.setWorldCode(dir, "  MI-MUNDO-123  ")
            assertEquals("MI-MUNDO-123", updated)
            assertEquals("MI-MUNDO-123", WorldCodeStore.getOrCreate(dir))
            assertTrue(Files.exists(dir.resolve("swapcraft_world.json")))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
