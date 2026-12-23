// 검사 예외가 없는 이유와 @Throws (노트 19-02_검사_예외가_없는_이유)
package core.failures

// region throws
class BrokenFormatException(message: String) : Exception(message)

class ConfigReader {
    fun readSilently(text: String): String =
        if ('=' in text) text else throw BrokenFormatException("=가 없어요: $text")

    @Throws(BrokenFormatException::class)
    fun read(text: String): String = readSilently(text)
}
// endregion

// region documented
/**
 * "이름=값"에서 값을 꺼낸다.
 *
 * @throws BrokenFormatException `=`가 없으면
 */
fun valueOf(line: String): String =
    if ('=' in line) line.substringAfter('=') else throw BrokenFormatException("=가 없어요: $line")
// endregion

// region lambda
fun valuesOf(lines: List<String>): List<String> = lines.map { valueOf(it) }
// endregion
