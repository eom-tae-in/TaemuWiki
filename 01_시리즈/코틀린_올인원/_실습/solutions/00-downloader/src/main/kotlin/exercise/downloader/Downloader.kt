package exercise.downloader

import exercise.downloader.Download.Cancelled
import exercise.downloader.Download.Done
import exercise.downloader.Download.Failed
import exercise.downloader.Download.Running
import exercise.downloader.Download.Waiting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 파일을 조각으로 나눠 주는 서버. 연결이 끊기면 IOException을 던진다 */
interface FileServer {
    suspend fun chunkCount(file: String): Int

    /** 조각 하나를 받고, 받은 바이트 수를 돌려준다 */
    suspend fun fetchChunk(file: String, index: Int): Int
}

/** 화면에 보여 줄 파일 하나의 상태 */
sealed interface Download {
    data object Waiting : Download

    data class Running(val percent: Int) : Download

    data class Done(val bytes: Int) : Download

    data class Failed(val reason: String) : Download

    data object Cancelled : Download
}

/** 여러 파일을 겹쳐서 받는다. 일은 모두 [scope]에 딸린다 */
class Downloader(
    private val scope: CoroutineScope,
    private val server: FileServer,
    limit: Int = 3,
    private val retries: Int = 2,
    private val timeout: Duration = 5.seconds,
) {
    private val slots = Semaphore(limit)
    private val jobs = mutableMapOf<String, Job>()
    private val states = MutableStateFlow<Map<String, Download>>(emptyMap())

    val downloads: StateFlow<Map<String, Download>> = states.asStateFlow()

    fun start(file: String) {
        val job = synchronized(jobs) {
            if (jobs[file]?.isActive == true) return
            show(file, Waiting)
            scope.launch(start = CoroutineStart.LAZY) { run(file) }.also { jobs[file] = it }
        }
        job.invokeOnCompletion { cause -> if (cause is CancellationException) showCancelled(file, job) }
        job.start()
    }

    fun cancel(file: String) {
        synchronized(jobs) { jobs[file] }?.cancel()
    }

    private suspend fun run(file: String) = slots.withPermit {
        try {
            show(file, Done(receive(file)))
        } catch (problem: Exception) {
            currentCoroutineContext().ensureActive()
            show(file, Failed(problem.message ?: "까닭을 몰라요"))
        }
    }

    private suspend fun receive(file: String): Int {
        show(file, Running(0))
        val count = ask { server.chunkCount(file) }
        var bytes = 0
        for (index in 0..<count) {
            bytes += ask { server.fetchChunk(file, index) }
            show(file, Running((index + 1) * 100 / count))
        }
        return bytes
    }

    private suspend fun <T : Any> ask(request: suspend () -> T): T = withRetry(retries) { withDeadline(timeout, request) }

    private fun showCancelled(file: String, job: Job) = synchronized(jobs) {
        if (jobs[file] === job) show(file, Cancelled)
    }

    private fun show(file: String, state: Download) = states.update { it + (file to state) }
}
