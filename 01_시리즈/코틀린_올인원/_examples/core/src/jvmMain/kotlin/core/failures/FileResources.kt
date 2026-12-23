// JVM의 파일과 use (노트 19-04_자원_관리와_use)
package core.failures

import java.io.File

// region file
fun countErrors(file: File): Int = file.bufferedReader().use { reader ->
    reader.lineSequence().count { "오류" in it }
}

fun countErrorsShorter(file: File): Int = file.useLines { lines -> lines.count { "오류" in it } }
// endregion
