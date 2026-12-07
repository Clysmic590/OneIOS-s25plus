package com.fahadali.oneos.core.root

import java.io.Closeable
import java.io.IOException
import java.io.PushbackReader
import java.io.Reader

internal class OutputLineTooLong(maxChars: Int) : IOException("the tool sent a line longer than $maxChars characters")

/** Reads protocol lines without allowing a peer to allocate an unbounded line in this app. */
internal class BoundedLineReader(reader: Reader, private val maxChars: Int) : Closeable {
    private val source = PushbackReader(reader, 8192)
    private val buffer = CharArray(8192)

    init { require(maxChars > 0) }

    fun readLine(): String? {
        val line = StringBuilder()
        while (true) {
            val n = source.read(buffer)
            if (n < 0) return if (line.isEmpty()) null else line.toString().removeSuffix("\r")
            if (n == 0) throw IOException("the tool's output made no progress")
            var newline = 0
            while (newline < n && buffer[newline] != '\n') newline++
            if (line.length + newline > maxChars) throw OutputLineTooLong(maxChars)
            line.append(buffer, 0, newline)
            if (newline < n) {
                if (newline + 1 < n) source.unread(buffer, newline + 1, n - newline - 1)
                return line.toString().removeSuffix("\r")
            }
        }
    }

    override fun close() = source.close()
}
