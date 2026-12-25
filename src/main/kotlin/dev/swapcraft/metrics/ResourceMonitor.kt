package dev.swapcraft.metrics

import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory

data class SystemSnapshot(
    val cores: Int,
    val freeMemoryMb: Long,
    val totalMemoryMb: Long,
    val cpuLoadPercent: Double,
    val isBusy: Boolean,
    val score: Double,
)

object ResourceMonitor {
    private const val BUSY_CPU_THRESHOLD = 60.0
    private const val BUSY_MIN_FREE_RAM_MB = 2500L
    private const val SUBSTANTIAL_RATIO = 1.50
    private const val SUBSTANTIAL_MIN_DELTA = 25.0

    fun sample(): SystemSnapshot {
        val osBean = ManagementFactory.getOperatingSystemMXBean() as? OperatingSystemMXBean
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val freeMb = (osBean?.freeMemorySize ?: Runtime.getRuntime().freeMemory()) / (1024L * 1024L)
        val totalMb = (osBean?.totalMemorySize ?: Runtime.getRuntime().maxMemory()) / (1024L * 1024L)
        val rawCpu = osBean?.cpuLoad ?: -1.0
        val cpuPct = if (rawCpu in 0.0..1.0) rawCpu * 100.0 else 25.0

        val isBusy = cpuPct >= BUSY_CPU_THRESHOLD || freeMb < BUSY_MIN_FREE_RAM_MB
        val cpuHeadroom = (100.0 - cpuPct).coerceAtLeast(5.0) / 100.0
        val ramScore = (freeMb / 1024.0).coerceIn(0.5, 24.0) * 10.0
        val coreScore = cores.coerceAtMost(16) * 8.0
        val score = (coreScore + ramScore) * (0.35 + 0.65 * cpuHeadroom)

        return SystemSnapshot(
            cores = cores,
            freeMemoryMb = freeMb,
            totalMemoryMb = totalMb,
            cpuLoadPercent = cpuPct,
            isBusy = isBusy,
            score = score,
        )
    }

    /** Requires a substantial gap (>= 50% higher AND >= 25 pts) so similar PCs never ping-pong. */
    fun isSubstantiallyBetter(candidateScore: Double, currentHostScore: Double): Boolean {
        if (currentHostScore <= 0.0) return candidateScore > 0.0
        return candidateScore >= currentHostScore * SUBSTANTIAL_RATIO &&
            (candidateScore - currentHostScore) >= SUBSTANTIAL_MIN_DELTA
    }
}
