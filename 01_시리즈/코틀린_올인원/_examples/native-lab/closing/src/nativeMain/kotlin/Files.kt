@file:OptIn(ExperimentalForeignApi::class)

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.posix.fclose
import platform.posix.fgets
import platform.posix.fopen

private const val LINE_SIZE = 256

class MissingFile(path: String) : Exception("$path 파일이 없어요")

// region read
/** C의 파일 함수와 널 포인터는 이 함수 밖으로 나가지 않는다 */
fun readLines(path: String): List<String> {
    val file = fopen(path, "r") ?: throw MissingFile(path)
    try {
        return memScoped {
            val line = allocArray<ByteVar>(LINE_SIZE)
            generateSequence { fgets(line, LINE_SIZE, file)?.toKString()?.trimEnd() }.toList()
        }
    } finally {
        fclose(file)
    }
}
// endregion
