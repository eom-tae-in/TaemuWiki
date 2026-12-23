// 노트: 11-09_null_검사의_JVM_컴파일(심화)
package interop.compiled

// region doors
fun shout(text: String): String = "$text!"
fun shoutMaybe(text: String?): String? = text
private fun whisper(text: String): String = "$text…"
internal fun hum(text: String): String = "$text~"
fun twice(count: Int): Int = count * 2
// endregion

// region from-java
fun nameLength(member: LooseMember): Int {
    val name: String = member.name()
    return name.length
}
// endregion

// region operators
fun force(text: String?): String = text!!
fun cast(value: Any?): String = value as String
fun lengthOrZero(text: String?): Int = text?.length ?: 0
// endregion

// region late
class Panel {
    lateinit var title: String
    fun show(): String = title
}
// endregion

fun useWhisper(): String = whisper("쉿")
