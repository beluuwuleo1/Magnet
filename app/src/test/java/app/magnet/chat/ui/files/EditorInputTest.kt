package app.magnet.chat.ui.files

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class EditorInputTest {
    @Test fun exactLimitAndEmptyAreAccepted() {
        val data = byteArrayOf(1, 2, 3)
        assertArrayEquals(data, ByteArrayInputStream(data).readEditorBytes(3))
        assertArrayEquals(byteArrayOf(), ByteArrayInputStream(byteArrayOf()).readEditorBytes(0))
    }

    @Test fun streamGrowthIsRejectedAfterOneExtraByte() {
        val stream = ByteArrayInputStream(ByteArray(100))
        val error = runCatching { stream.readEditorBytes(3) }.exceptionOrNull() as EditorInputTooLarge
        assertEquals(4L, error.observedBytes)
        assertEquals(96, stream.available())
    }

    @Test fun zeroLengthBulkReadStillMakesProgress() {
        val stream = object : InputStream() {
            private var next = 0
            override fun read(): Int = if (next < 3) ++next else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        assertArrayEquals(byteArrayOf(1, 2, 3), stream.readEditorBytes(3))
    }
}
