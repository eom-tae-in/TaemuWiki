// 노트: 52-02_Android_Studio와_VS_Code
package core.tooling

// region frame
fun frame(json: String): ByteArray {
    val body = json.encodeToByteArray()
    return "Content-Length: ${body.size}\r\n\r\n".encodeToByteArray() + body
}
// endregion

// region unframe
fun unframe(message: ByteArray): String {
    val text = message.decodeToString()
    val length = text.substringAfter("Content-Length: ").substringBefore("\r\n").toInt()
    val bodyStart = text.indexOf("\r\n\r\n") + 4
    return message.decodeToString(bodyStart, bodyStart + length)
}
// endregion

// region edit
data class TextEdit(
    val line: Int, val start: Int, val end: Int,
    val newText: String,
)

fun applyEdits(source: String, edits: List<TextEdit>): String {
    val lines = source.lines().toMutableList()
    for (edit in edits.sortedByDescending { it.start }) {
        val line = lines[edit.line]
        lines[edit.line] = line.replaceRange(edit.start, edit.end, edit.newText)
    }
    return lines.joinToString("\n")
}
// endregion
