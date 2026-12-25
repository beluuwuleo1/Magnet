package app.magnet.chat.ui.files

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal const val MAX_EDIT_BYTES = 16_000_000L

internal class EditorInputTooLarge(val observedBytes: Long) : IOException("File exceeds the editor size limit")

/** A size hint is not authoritative for remote or concurrently modified files. */
internal fun InputStream.readEditorBytes(limit: Long = MAX_EDIT_BYTES): ByteArray {
    require(limit in 0..Int.MAX_VALUE.toLong())
    val output = ByteArrayOutputStream(minOf(limit, 8192L).toInt())
    val chunk = ByteArray(8192)
    var total = 0L
    while (true) {
        // Read at most one byte past the limit; never allocate an unbounded buffer.
        val count = read(chunk, 0, minOf(chunk.size.toLong(), limit - total + 1).toInt())
        if (count < 0) break
        if (count == 0) {
            val byte = read()
            if (byte < 0) break
            if (++total > limit) throw EditorInputTooLarge(total)
            output.write(byte)
        } else {
            total += count
            if (total > limit) throw EditorInputTooLarge(total)
            output.write(chunk, 0, count)
        }
    }
    return output.toByteArray()
}
