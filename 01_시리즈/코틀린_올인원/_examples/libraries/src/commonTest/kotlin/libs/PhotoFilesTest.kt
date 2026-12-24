package libs

import kotlinx.io.Buffer
import kotlinx.io.EOFException
import kotlinx.io.files.FileNotFoundException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PhotoFilesTest {
    private val file = Path(SystemTemporaryDirectory, "kai-photo-${Random.nextLong()}")

    @AfterTest
    fun cleanUp() = SystemFileSystem.delete(file, mustExist = false)

    // region png-bytes
    private fun pngHeader(width: Int, height: Int) = Buffer().apply {
        write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        writeInt(13)
        writeString("IHDR")
        writeInt(width)
        writeInt(height)
    }
    // endregion

    @Test
    fun bufferIsAQueue() =
        assertEquals("7 바이트, 258, 산, 남은 것 0", firstInFirstOut())

    @Test
    fun readsTheSizeWithoutReadingThePicture() {
        // region sizes
        assertEquals(PhotoSize(1920, 1080), photoSize(pngHeader(1920, 1080)))
        assertNull(photoSize(Buffer().apply { writeString("이건 사진이 아니라 글이에요") }))
        assertNull(photoSize(Buffer().apply { writeString("짧은 글") }))
        // endregion
    }

    @Test
    fun peekLeavesTheBytes() {
        val notPhoto = Buffer().apply { writeString("이건 사진이 아니라 글이에요") }
        val sizeBefore = notPhoto.size
        photoSize(notPhoto)
        assertEquals(sizeBefore, notPhoto.size)
    }

    @Test
    fun readsFromAFile() {
        SystemFileSystem.sink(file).use { sink ->
            val header = pngHeader(640, 480)
            sink.write(header, header.size)
        }
        assertEquals(PhotoSize(640, 480), photoSizeOf(file))
    }

    @Test
    fun writesAndReadsLines() {
        writeTitles(file, listOf("바다", "산"))
        assertEquals(listOf("바다", "산"), readTitles(file))
    }

    @Test
    fun nothingIsWrittenBeforeClose() =
        assertEquals(listOf(0L, 14L), sizesAroundClose(file))

    @Test
    fun secondBufferMissesWhatTheFirstTook() {
        writeTitles(file, listOf("바다", "산"))
        assertEquals(listOf("바다", null), bufferedTwice(file))
    }

    @Test
    fun missingFileAndMissingBytes() {
        assertFailsWith<FileNotFoundException> { readTitles(Path(file, "없는 파일")) }
        // region too-short
        val three = Buffer().apply { write(byteArrayOf(1, 2, 3)) }
        assertFailsWith<EOFException> { three.readInt() }
        assertEquals(3, three.size)
        // endregion
    }
}
