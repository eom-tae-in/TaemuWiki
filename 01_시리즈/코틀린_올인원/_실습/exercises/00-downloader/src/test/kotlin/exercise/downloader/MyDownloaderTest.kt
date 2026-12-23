package exercise.downloader

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// 내 테스트를 세 개 이상 더해요. 아래는 모양을 보여 주는 예예요.
class MyDownloaderTest {
    @Test
    fun emptyFileIsDoneAtOnce() = runTest {
        val emptyFiles = object : FileServer {
            override suspend fun chunkCount(file: String): Int = 0
            override suspend fun fetchChunk(file: String, index: Int): Int = error("부르면 안 돼요")
        }
        val downloader = Downloader(backgroundScope, emptyFiles)
        downloader.start("빈 파일")
        assertEquals(Download.Done(0), downloader.downloads.first { it["빈 파일"] is Download.Done }["빈 파일"])
    }
}
