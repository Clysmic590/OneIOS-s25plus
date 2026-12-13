package com.fahadali.oneos.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OneiosPerformanceTest {
    @Test fun readsOnlyBoundedHostMeasurements() {
        val report = OneiosPerformance.fromLines(listOf(
            "[ 49725.818] xnuhost I display: 10 s: flushes 75, copy mean 1243 us",
            "[ 49743.664] xnuhost I thermal: 30 s: host CPU 435%; battery 34.4 C, Discharging -3539843 mA; case 34.5 C, SoC 103.0 C",
            "[ 49745.914] xnuhost I display: 10 s: flushes 44",
            "[ 49750.000] guest I display: 1 s: flushes 9999",
            "[ 49755.000] xnuhost I thermal: 30 s: host CPU 1%; battery 999.0 C; case 41.0 C, SoC 90.0 C",
        ))
        assertEquals(2, report.display.size)
        assertEquals(5.95, report.displayAverage!!, 0.001)
        assertEquals(103.0, report.soc.first().value, 0.001)
        assertEquals(41.0, report.case.last().value, 0.001)
        assertEquals(1, report.battery.size)
    }

    @Test fun emptyOrInvalidLogsDoNotProduceMetrics() {
        val report = OneiosPerformance.fromLines(listOf(
            "[ 2.0] xnuhost I display: 0 s: flushes 10",
            "[ 3.0] xnuhost I thermal: battery -100 C",
            "random text",
        ))
        assertTrue(!report.hasReadings)
    }

    @Test fun readsNewFrameTelemetryEvenWhenDisplayFlushesAreZero() {
        val report = OneiosPerformance.fromLines(listOf(
            "[ 151762.852] xnuhost I display: 10 s: 8 frames copied by the helper, 0 flushes of xnuhost's own copy; 414 answered at the send",
            "[ 151766.399] xnuhost I frame: 10 s: 334 guest frames (33.1/s), 330 of them under 0.5 s apart",
            "[ 151776.436] xnuhost I frame: 10 s: 390 guest frames (39.0/s)",
        ))
        assertEquals(2, report.display.size)
        assertEquals(36.2, report.displayAverage!!, 0.001)
    }
}
