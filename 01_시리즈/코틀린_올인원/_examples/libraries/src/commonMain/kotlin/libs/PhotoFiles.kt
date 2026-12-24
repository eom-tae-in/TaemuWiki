package libs

import kotlinx.io.Buffer
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.bytestring.ByteString
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteString
import kotlinx.io.readLine
import kotlinx.io.readString
import kotlinx.io.writeString

// region queue
fun firstInFirstOut(): String {
    val buffer = Buffer()
    buffer.writeInt(258)
    buffer.writeString("산")
    val sizeBefore = buffer.size
    val number = buffer.readInt()
    val text = buffer.readString()
    return "$sizeBefore 바이트, $number, $text, 남은 것 ${buffer.size}"
}
// endregion

// region photo-size
data class PhotoSize(val width: Int, val height: Int)

private val pngMark = ByteString(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
)

fun photoSize(source: Source): PhotoSize? {
    if (!source.request(24)) return null
    if (source.peek().readByteString(8) != pngMark) return null
    source.skip(16)
    return PhotoSize(source.readInt(), source.readInt())
}
// endregion

// region files
fun photoSizeOf(file: Path): PhotoSize? =
    SystemFileSystem.source(file).buffered().use { source -> photoSize(source) }

fun writeTitles(file: Path, titles: List<String>) {
    SystemFileSystem.sink(file).buffered().use { sink ->
        for (title in titles) sink.writeString("$title\n")
    }
}

fun readTitles(file: Path): List<String> =
    SystemFileSystem.source(file).buffered().use { source ->
        generateSequence { source.readLine() }.toList()
    }
// endregion

// region forgotten-close
fun sizesAroundClose(file: Path): List<Long> {
    val sink = SystemFileSystem.sink(file).buffered()
    sink.writeString("제목 하나\n")
    val beforeClose = sizeOf(file)
    sink.close()
    return listOf(beforeClose, sizeOf(file))
}

private fun sizeOf(file: Path): Long = SystemFileSystem.metadataOrNull(file)?.size ?: 0
// endregion

// region two-buffers
fun bufferedTwice(file: Path): List<String?> =
    SystemFileSystem.source(file).use { raw ->
        listOf(raw.buffered().readLine(), raw.buffered().readLine())
    }
// endregion
