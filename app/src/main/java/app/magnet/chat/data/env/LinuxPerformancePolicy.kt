package app.magnet.chat.data.env

import android.app.ActivityManager
import android.content.Context

/** User-selectable process limits, not kernel modifications. No root required. */
object LinuxPerformancePolicy {
    private const val PREFS = "aether_linux_performance"
    private const val ENABLED = "adaptive"
    fun enabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, true)
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled).apply()
    }
    fun jobs(cpus: Int, memoryBytes: Long, lowRam: Boolean): Int {
        val gib = 1024L * 1024 * 1024
        val memoryLimit = when {
            lowRam || memoryBytes < 3 * gib -> 1
            memoryBytes < 6 * gib -> 2
            else -> 4
        }
        return cpus.coerceIn(1, memoryLimit)
    }
    fun variables(jobs: Int): Map<String, String> {
        val n = jobs.coerceIn(1, 4).toString()
        return mapOf("CMAKE_BUILD_PARALLEL_LEVEL" to n, "CARGO_BUILD_JOBS" to n,
            "OMP_NUM_THREADS" to n, "OPENBLAS_NUM_THREADS" to n, "NUMEXPR_MAX_THREADS" to n)
    }
    fun environment(context: Context): Map<String, String> {
        if (!enabled(context)) return emptyMap()
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memory = ActivityManager.MemoryInfo()
        val total = runCatching { manager?.getMemoryInfo(memory); memory.totalMem }.getOrDefault(0L)
        return variables(jobs(Runtime.getRuntime().availableProcessors(), total, manager?.isLowRamDevice ?: true))
    }
}
