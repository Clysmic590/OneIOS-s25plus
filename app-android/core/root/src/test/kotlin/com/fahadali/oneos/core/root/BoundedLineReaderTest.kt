package com.fahadali.oneos.core.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.StringReader

class BoundedLineReaderTest {
    @Test
    fun keepsLinesAndCrLfAcrossBufferedReads() {
        BoundedLineReader(StringReader("${"x".repeat(9000)}\r\nnext\n"), 9001).use { lines ->
            assertEquals("x".repeat(9000), lines.readLine())
            assertEquals("next", lines.readLine())
            assertNull(lines.readLine())
        }
    }

    @Test
    fun rejectsAnOversizedLineBeforeReadingItAll() {
        BoundedLineReader(StringReader("a".repeat(100_000)), 64 * 1024).use { lines ->
            assertThrows(OutputLineTooLong::class.java) { lines.readLine() }
        }
    }
}
