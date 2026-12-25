package dev.swapcraft.metrics

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResourceMonitorTest {
    @Test
    fun `sample returns valid bounded system metrics`() {
        val snap = ResourceMonitor.sample()
        assertTrue(snap.cores >= 1)
        assertTrue(snap.freeMemoryMb >= 0L)
        assertTrue(snap.totalMemoryMb >= 0L)
        assertTrue(snap.cpuLoadPercent in 0.0..100.0)
        assertTrue(snap.score > 0.0)
    }

    @Test
    fun `isSubstantiallyBetter prevents ping pong on similar scores`() {
        assertFalse(ResourceMonitor.isSubstantiallyBetter(100.0, 100.0))
        assertFalse(ResourceMonitor.isSubstantiallyBetter(120.0, 100.0))
        assertFalse(ResourceMonitor.isSubstantiallyBetter(149.9, 100.0))
    }

    @Test
    fun `isSubstantiallyBetter requires both 50 percent ratio and 25 point delta`() {
        // Ratio >= 1.5x (30 / 20 = 1.5), but delta is only 10 (< 25)
        assertFalse(ResourceMonitor.isSubstantiallyBetter(30.0, 20.0))
        // Delta >= 25 (230 - 200 = 30), but ratio is 1.15 (< 1.5)
        assertFalse(ResourceMonitor.isSubstantiallyBetter(230.0, 200.0))
        // Both satisfied: 150 >= 100 * 1.5 AND 150 - 100 >= 25
        assertTrue(ResourceMonitor.isSubstantiallyBetter(150.0, 100.0))
        assertTrue(ResourceMonitor.isSubstantiallyBetter(200.0, 100.0))
    }

    @Test
    fun `isSubstantiallyBetter handles non-positive host score`() {
        assertTrue(ResourceMonitor.isSubstantiallyBetter(10.0, 0.0))
        assertFalse(ResourceMonitor.isSubstantiallyBetter(0.0, 0.0))
        assertFalse(ResourceMonitor.isSubstantiallyBetter(-5.0, -10.0))
    }
}
