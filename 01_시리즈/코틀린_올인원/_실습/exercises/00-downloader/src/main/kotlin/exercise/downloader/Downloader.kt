// 체크포인트: 동시 다운로드 관리자 (노트 00-07_코루틴·동시성_집중_경로, 안내 실습_00_동시_다운로드_관리자)
package exercise.downloader

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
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
    /** 자리가 나기를 기다린다 */
    data object Waiting : Download

    data class Running(val percent: Int) : Download

    data class Done(val bytes: Int) : Download

    data class Failed(val reason: String) : Download

    data object Cancelled : Download
}

/**
 * 여러 파일을 겹쳐서 받는다.
 *
 * @param scope 이 관리자의 일이 딸릴 스코프. 취소되면 받던 것이 모두 멈춘다
 * @param limit 한꺼번에 받는 파일 수
 * @param retries 한 요청이 실패했을 때 다시 해 보는 횟수. 쉬는 시간은 1초, 2초, 4초…로 두 배씩 늘어난다
 * @param timeout 한 요청을 기다리는 시간. 넘으면 실패한 것으로 보고 다시 해 본다
 */
class Downloader(
    private val scope: CoroutineScope,
    private val server: FileServer,
    limit: Int = 3,
    private val retries: Int = 2,
    private val timeout: Duration = 5.seconds,
) {
    /** 시작한 순서대로, 파일마다 지금 상태 */
    val downloads: StateFlow<Map<String, Download>> get() = TODO("상태를 담을 곳")

    /** 받기 시작한다. 이미 기다리거나 받는 중이면 아무 일도 하지 않는다. 끝난 파일은 처음부터 다시 받는다 */
    fun start(file: String): Unit = TODO("받기 시작하기")

    /** 기다리거나 받는 중이면 멈춘다 */
    fun cancel(file: String): Unit = TODO("멈추기")
}
