package app.magnet.chat.ui.files
import java.io.ByteArrayInputStream
import java.io.InputStream
fun main() {
    var checks = 0
    fun verify(value: Boolean) { check(value); checks++ }
    val utf8 = "Привет 🌌\r\nsecond\r\n".toByteArray()
    val utf16 = byteArrayOf(0xff.toByte(), 0xfe.toByte()) + "a😀\r\nb".toByteArray(Charsets.UTF_16LE)
    val bom8 = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte())
    val bom16be = byteArrayOf(0xfe.toByte(), 0xff.toByte())
    for (bytes in listOf(utf8, utf16, bom8 + "abc\n".toByteArray(), bom16be + "🧪\n".toByteArray(Charsets.UTF_16BE), byteArrayOf(), bom8)) {
        val dec = EditorFileCodec.decode(bytes)!!
        verify(EditorFileCodec.encode(dec, dec.text).contentEquals(bytes))
    }
    verify(EditorFileCodec.decode(bom8 + byteArrayOf(0xc3.toByte())) == null)
    verify(EditorFileCodec.decode(byteArrayOf(0xff.toByte(),0xfe.toByte(),65)) == null)
    verify(EditorFileCodec.decode(bom16be + byteArrayOf(0xd8.toByte(),0)) == null)
    verify(EditorFileCodec.decode(byteArrayOf(65,0,66)) == null)
    verify(runCatching { EditorFileCodec.encode(EditorFileCodec.decode(utf8)!!,"\uD800") }.isFailure)
    verify(ByteArrayInputStream(byteArrayOf(1,2,3)).readEditorBytes(3).contentEquals(byteArrayOf(1,2,3)))
    verify(ByteArrayInputStream(byteArrayOf()).readEditorBytes(0).isEmpty())
    val input=ByteArrayInputStream(ByteArray(100)); val error=runCatching { input.readEditorBytes(3) }.exceptionOrNull()
    verify(error is EditorInputTooLarge && error.observedBytes==4L && input.available()==96)
    val zero=object:InputStream(){var n=0;override fun read()=if(n<3)++n else -1;override fun read(b:ByteArray,off:Int,len:Int)=0}
    verify(zero.readEditorBytes(3).contentEquals(byteArrayOf(1,2,3)))
    val paths=(0..9999).map { "src/file%04d.kt".format(it) }
    verify(rankQuickOpen(paths.reversed(), "file") == paths.take(80))
    verify(rankQuickOpen(paths + "lib/file", "file").first() == "lib/file")
    verify(rankQuickOpen(paths, "missing").isEmpty())
    verify(rankQuickOpen(listOf("src/main.kt","src/ModelPicker.kt"), "mdp") == listOf("src/ModelPicker.kt"))
    verify(rankQuickOpen(paths, "") == paths.take(80))
    println("PASS: $checks standalone Kotlin checks")
}
