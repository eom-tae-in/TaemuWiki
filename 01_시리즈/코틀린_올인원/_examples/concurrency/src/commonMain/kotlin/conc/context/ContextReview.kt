// 노트: 26-99_컨텍스트·디스패처·Job_복습
package conc.context

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

// region quiz-name
suspend fun quizName(): List<String?> = coroutineScope {
    val log = mutableListOf<String?>()
    launch(CoroutineName("가")) {
        launch { log += nameHere() }.join()
        withContext(CoroutineName("나")) {
            launch { log += nameHere() }
        }
        log += nameHere()
    }.join()
    log
}
// endregion

// region quiz-state
suspend fun quizState(): List<String> = coroutineScope {
    var inner: Job? = null
    val outer = launch {
        inner = launch { delay(1_000) }
        delay(100)
    }
    delay(200)
    val waiting = outer.flags()
    inner?.cancelAndJoin()
    outer.join()
    listOf(waiting, inner?.flags().orEmpty(), outer.flags())
}
// endregion

// region album
class AlbumExporter(
    private val reading: CoroutineDispatcher,
    private val shrinking: CoroutineDispatcher,
    context: CoroutineContext,
) : AutoCloseable {
    private val scope = CoroutineScope(context + SupervisorJob() + CoroutineName("앨범"))
    private var current: Job? = null
    var status = "쉬는 중"
        private set

    fun export(photos: List<String>) {
        current?.cancel()
        current = scope.launch {
            status = "내보내는 중"
            status = makeAlbum(photos)
        }
    }

    fun stop() {
        current?.cancel()
        status = "멈춤"
    }

    override fun close() = scope.cancel()

    private suspend fun makeAlbum(photos: List<String>): String = coroutineScope {
        photos.map { photo -> async(CoroutineName(photo)) { shrink(read(photo)) } }
            .awaitAll()
            .joinToString()
    }

    private suspend fun read(photo: String): String = withContext(reading) {
        delay(100)
        "$photo.jpg"
    }

    private suspend fun shrink(photo: String): String = withContext(shrinking) {
        delay(50)
        "작은 $photo"
    }
}
// endregion
