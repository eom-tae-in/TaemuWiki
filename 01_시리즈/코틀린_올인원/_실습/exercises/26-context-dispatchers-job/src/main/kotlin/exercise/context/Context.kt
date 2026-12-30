// 실습: 컨텍스트·디스패처·Job (노트 26-99_컨텍스트·디스패처·Job_복습, 안내 실습_26_컨텍스트_디스패처_Job)
package exercise.context

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

class RequestId(val value: String) : AbstractCoroutineContextElement(RequestId) {
    companion object Key : CoroutineContext.Key<RequestId>
}

/** 1. 지금 코루틴의 RequestId를 앞에 붙인다. "[r-7] 저장". 없으면 "[요청 없음] 저장" */
suspend fun tagged(message: String): String = TODO("1번 문제")

/**
 * 2. 사진을 읽고 푸는 클래스. read는 reading 디스패처에서, decode는 decoding 디스패처에서 부른다.
 *
 * 부르는 쪽의 디스패처는 load가 끝난 뒤에도 그대로여야 한다.
 */
class PhotoLoader(private val reading: CoroutineDispatcher, private val decoding: CoroutineDispatcher) {
    suspend fun load(name: String, read: suspend (String) -> String, decode: suspend (String) -> String): String =
        TODO("2번 문제")
}

/** 3. Job의 상태를 낱말로 바꾼다. "시작 전", "진행 중", "멈추는 중", "멈춤", "완료" */
fun Job.word(): String = TODO("3번 문제")

/** 4. 앞의 일을 취소하고, 그 정리까지 끝난 뒤에 start로 새 일을 시작해 돌려준다. old가 null이면 바로 시작한다 */
suspend fun replaceJob(old: Job?, start: () -> Job): Job = TODO("4번 문제")

/**
 * 5. 이름 붙은 일을 여러 개 돌리는 게시판.
 *
 * 일 하나가 실패해도 다른 일은 계속된다. stopAll은 돌고 있는 일을 모두 멈추지만 그 뒤에도 add할 수 있다.
 * close 뒤에는 add한 일이 실행되지 않는다. work 안에서 CoroutineName을 꺼내면 name이 나와야 한다.
 */
class TaskBoard(context: CoroutineContext) : AutoCloseable {
    /** 아직 끝나지 않은 일의 수 */
    val running: Int get() = TODO("5번 문제")

    fun add(name: String, work: suspend () -> Unit): Unit = TODO("5번 문제")

    fun stopAll(): Unit = TODO("5번 문제")

    override fun close(): Unit = TODO("5번 문제")
}
