// 노트: 35-04_표준_라이브러리의_입출력
package core.stdlib

import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.useLines
import kotlin.io.path.writeText

// region write
fun writeDay(folder: Path, day: String, lines: List<String>): Path {
    folder.createDirectories()
    val file = folder / "$day.txt"
    file.writeText(lines.joinToString("\n", postfix = "\n"))
    return file
}
// endregion

// region add
fun addLine(file: Path, line: String) = file.appendText("$line\n")
// endregion

// region read
fun dayTotal(file: Path): Int = file.useLines { lines -> sumLines(lines) }
// endregion

// region leak
fun leakedLines(file: Path): Sequence<String> = file.useLines { it }
// endregion

// region safe
fun replaceText(file: Path, text: String) {
    val draft = file.resolveSibling("${file.fileName}.draft")
    draft.writeText(text)
    draft.moveTo(file, overwrite = true)
}
// endregion

fun textOrEmpty(file: Path): String = if (file.exists()) file.readText() else ""

fun main() {
    println("오늘 쓴 돈을 한 줄에 하나씩 적어요. 다 적으면 Ctrl+D를 눌러요")
    println("모두 ${sumLines(generateSequence(::readlnOrNull))}원이에요")
}
