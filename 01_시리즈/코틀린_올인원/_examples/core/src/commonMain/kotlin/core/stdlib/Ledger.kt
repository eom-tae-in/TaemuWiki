// 노트: 35-04_표준_라이브러리의_입출력
package core.stdlib

// region sum
fun sumLines(lines: Sequence<String>): Int =
    lines.mapNotNull { line -> line.substringAfterLast(' ').toIntOrNull() }.sum()
// endregion
