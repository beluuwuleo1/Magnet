package app.magnet.chat.data.env

import org.junit.Assert.*
import org.junit.Test

class LinuxPerformancePolicyTest {
    @Test fun limitsWorkersForMemoryAndCpu() {
        val gib = 1024L * 1024 * 1024
        assertEquals(1, LinuxPerformancePolicy.jobs(8, 2 * gib, false))
        assertEquals(1, LinuxPerformancePolicy.jobs(8, 12 * gib, true))
        assertEquals(2, LinuxPerformancePolicy.jobs(8, 4 * gib, false))
        assertEquals(4, LinuxPerformancePolicy.jobs(8, 8 * gib, false))
        assertEquals(2, LinuxPerformancePolicy.jobs(2, 8 * gib, false))
        assertEquals(1, LinuxPerformancePolicy.jobs(0, 0, false))
        assertTrue(LinuxPerformancePolicy.variables(9).values.all { it == "4" })
    }
}
