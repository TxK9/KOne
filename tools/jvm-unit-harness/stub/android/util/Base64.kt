package android.util

// Minimal JVM stand-in for android.util.Base64, used only by the
// harness. Like Android, it ignores line breaks and accepts missing padding.
object Base64 {
    const val DEFAULT = 0
    const val NO_WRAP = 2

    @JvmStatic
    fun decode(str: String, flags: Int): ByteArray =
        java.util.Base64.getDecoder().decode(str.filterNot { it == '\n' || it == '\r' })

    @JvmStatic
    fun encodeToString(input: ByteArray, flags: Int): String =
        java.util.Base64.getEncoder().encodeToString(input)
}
