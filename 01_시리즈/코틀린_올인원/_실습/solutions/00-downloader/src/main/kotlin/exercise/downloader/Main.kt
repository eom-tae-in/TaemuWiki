package exercise.downloader

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** 가끔 끊기는 가짜 서버로 직접 써 본다. 고치지 않아도 된다 */
private object FlakyServer : FileServer {
    override suspend fun chunkCount(file: String): Int = file.length + 2

    override suspend fun fetchChunk(file: String, index: Int): Int {
        delay(Random.nextInt(100, 400).milliseconds)
        if (Random.nextInt(8) == 0) throw IOException("연결이 끊겼어요")
        return 1_000
    }
}

fun main() = runBlocking {
    val downloader = Downloader(this, FlakyServer, limit = 2)
    listOf("바다.png", "고양이.png", "노을.mp4", "메뉴판.pdf").forEach(downloader::start)
    launch {
        delay(600.milliseconds)
        println("--- 메뉴판.pdf는 그만 받을게요")
        downloader.cancel("메뉴판.pdf")
    }
    downloader.downloads.takeWhile { files -> files.values.any { it.isActive } }.collect { println(it) }
    println(downloader.downloads.value)
}

private val Download.isActive: Boolean get() = this is Download.Waiting || this is Download.Running
