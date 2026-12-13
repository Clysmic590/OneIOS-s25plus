package com.fahadali.oneos.core.model

/** Bounded, local-only performance readings from the most recent xnuhost log. */
object OneiosPerformance {
    data class Sample(val second: Double, val value: Double)
    data class Report(
        val display: List<Sample>,
        val soc: List<Sample>,
        val case: List<Sample>,
        val battery: List<Sample>,
        val displayAverage: Double?,
    ) {
        val hasReadings: Boolean get() = display.isNotEmpty() || soc.isNotEmpty() || case.isNotEmpty() || battery.isNotEmpty()
    }

    private val hostLine = Regex("""^\[\s*([0-9]+(?:\.[0-9]+)?)\]\s+xnuhost [A-Z] (.*)$""")
    private val displayLine = Regex("""^display: ([0-9]+(?:\.[0-9]+)?) s: flushes ([0-9]+)\b""")
    private val frameLine = Regex("""^frame: ([0-9]+(?:\.[0-9]+)?) s: ([0-9]+) guest frames\b""")
    private val socValue = Regex("""\bSoC ([0-9]+(?:\.[0-9]+)?) C\b""")
    private val caseValue = Regex("""\bcase ([0-9]+(?:\.[0-9]+)?) C\b""")
    private val batteryValue = Regex("""\bbattery ([0-9]+(?:\.[0-9]+)?) C\b""")

    fun fromLines(lines: Iterable<String>): Report {
        val display = ArrayList<Sample>()
        val soc = ArrayList<Sample>()
        val case = ArrayList<Sample>()
        val battery = ArrayList<Sample>()
        var first: Double? = null
        var totalFlushes = 0.0
        var totalSeconds = 0.0
        for (line in lines) {
            val host = hostLine.matchEntire(line) ?: continue
            val time = host.groupValues[1].toDoubleOrNull() ?: continue
            if (!time.isFinite()) continue
            val text = host.groupValues[2]
            val relative = time - (first ?: time.also { first = it })
            if (relative < 0) continue
            // New runtimes report guest frames separately from display acknowledgements.
            // The old display line can say zero flushes even when hundreds of frames ran.
            (frameLine.find(text) ?: displayLine.find(text))?.let { match ->
                val seconds = match.groupValues[1].toDoubleOrNull()
                val flushes = match.groupValues[2].toDoubleOrNull()
                if (seconds != null && flushes != null && seconds in 0.01..300.0 && flushes in 0.0..300_000.0) {
                    val rate = flushes / seconds
                    if (rate in 0.0..1000.0) {
                        display += Sample(relative, rate)
                        totalFlushes += flushes
                        totalSeconds += seconds
                    }
                }
            }
            if (text.startsWith("thermal: ")) {
                fun add(pattern: Regex, out: MutableList<Sample>) {
                    val value = pattern.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
                    if (value != null && value in -40.0..180.0) out += Sample(relative, value)
                }
                add(socValue, soc)
                add(caseValue, case)
                add(batteryValue, battery)
            }
        }
        return Report(display, soc, case, battery, if (totalSeconds > 0) totalFlushes / totalSeconds else null)
    }
}
