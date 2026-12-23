package conc.internals

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InternalsTest {
    @Test
    fun cps() {
        assertEquals("콩 가루 커피", makeCoffee())
        var made = ""
        makeCoffeeThen { made = it }
        assertEquals("콩 가루 커피", made)
        assertEquals(listOf("바깥은 다른 일", "콩 가루 커피"), lateCoffee())
        assertEquals("콩 가루 커피", coffeeWithContinuation())
        val log = mutableListOf<String>()
        val grinder = SlowGrinder()
        later { log += coffee(grinder) }
        assertEquals(emptyList(), log)
        grinder.finish()
        assertEquals(listOf("콩 가루 커피"), log)
    }

    @Test
    fun resuming() {
        assertEquals(listOf("바로 끝: 1000원", "멈춤"), askTwoPrices())
        assertEquals(
            listOf("방문 시작", "초인종", "── 바깥 ──", "문이 열림", "들은 말: 어서 와", "완료 콜백"),
            visitDemo(),
        )
        val log = mutableListOf<String>()
        val answer = Answer()
        val ask: suspend () -> Unit = { politeQuestion(answer, log) }
        ask.startCoroutine(Continuation(EmptyCoroutineContext) { })
        answer.give("네")
        ask.startCoroutine(Continuation(EmptyCoroutineContext) { })
        answer.fail(IllegalStateException("전화 끊김"))
        assertEquals(listOf("답: 네", "못 들음: 전화 끊김"), log)
    }

    @Test
    fun lowLevel() {
        assertEquals(listOf("식탁 차리기", "피자 먹기"), dinner())
        assertEquals(listOf("만들기만 함", "본문", "끝"), createThenStart())
        assertEquals(
            listOf(
                "[이어 실행]", "코루틴: 물 200ml를 끓이기 시작",
                "[이어 실행]", "코루틴: 찻잎 1스푼을 넣음",
                "[이어 실행]", "코루틴: 차 1잔 완성 (물 200ml)",
            ),
            notedTea(),
        )
        val log = mutableListOf<String>()
        val box = Mailbox()
        box.put("첫 편지")
        later { log += box.take(); log += box.take() }
        assertEquals(listOf("첫 편지"), log)
        box.put("둘째 편지")
        assertEquals(listOf("첫 편지", "둘째 편지"), log)
    }

    @Test
    fun wrappedCallback() = runTest {
        val camera = Camera()
        val photo = async { camera.photo().name }
        runCurrent()
        camera.deliver(Photo("바다"))
        assertEquals("바다", photo.await())

        val log = mutableListOf<String?>()
        launch { try { camera.photo() } catch (e: IllegalStateException) { log += e.message } }
        runCurrent()
        camera.breakDown()
        runCurrent()
        assertEquals(listOf<String?>("렌즈 고장"), log)
    }

    @Test
    fun cancelledWhileWaiting() = runTest {
        val camera = Camera()
        val job = launch { camera.photo() }
        runCurrent()
        assertEquals(1, camera.waitingCount)
        job.cancelAndJoin()
        assertEquals(0, camera.waitingCount)

        val deaf = launch { camera.photoDeaf() }
        runCurrent()
        deaf.cancel()
        runCurrent()
        assertFalse(deaf.isCompleted)
        assertEquals(1, camera.waitingCount)
        camera.deliver(Photo("늦은 사진"))
        runCurrent()
        assertTrue(deaf.isCompleted)
    }

    @Test
    fun cancelledOnTheWayBack() = runTest {
        for ((take, closed) in listOf(Camera::photo to false, Camera::photoClosing to true)) {
            val camera = Camera()
            val photo = Photo("바다")
            var outcome = "없음"
            val job = launch { try { take(camera); outcome = "받음" } catch (e: CancellationException) { outcome = "취소"; throw e } }
            runCurrent()
            camera.deliver(photo)
            job.cancel()
            runCurrent()
            assertEquals("취소", outcome)
            assertEquals(closed, photo.closed)
        }
    }

    @Test
    fun resumedTwice() = runTest {
        lateinit var callback: PhotoCallback
        val job = launch {
            suspendCancellableCoroutine<Photo> { continuation ->
                callback = object : PhotoCallback {
                    override fun onReady(photo: Photo) = continuation.resume(photo)
                    override fun onError(cause: Exception) = Unit
                }
            }
        }
        runCurrent()
        callback.onReady(Photo("하나"))
        assertFailsWith<IllegalStateException> { callback.onReady(Photo("둘")) }
        job.join()
    }

    @Test
    fun dispatching() {
        assertEquals(
            listOf("줄 세움", "줄 세움", "launch 둘 다 돌아옴", "가1", "줄 세움", "나1", "줄 세움", "가2", "나2"),
            twoGuests(),
        )
        assertEquals(listOf("바로 시작", "줄 세움", "launch 돌아옴", "이어서"), undispatched())
        assertEquals(listOf("줄 세움", "launch 돌아옴", "본문"), immediate(alreadyHere = false))
        assertEquals(listOf("본문", "launch 돌아옴"), immediate(alreadyHere = true))
        assertEquals(listOf("바깥 1", "바깥 2", "안", "launch 돌아옴"), unconfined())
    }

    @Test
    fun sequences() {
        assertEquals(
            listOf("손님: 앉음", "주방: 첫 접시", "손님: 국 먹음", "주방: 둘째 접시", "손님: 밥 먹음", "주방: 문 닫음"),
            passingPlates(),
        )
        assertEquals(listOf(0L, 1, 1, 2, 3, 5, 8), fibonacci.take(7).toList())
        val root = Folder("집", listOf(Folder("사진", listOf(Folder("바다"))), Folder("음악")))
        assertEquals(listOf("집", "사진", "바다", "음악"), root.walk().toList())
        assertEquals(listOf("열기", "첫 줄"), leftOpen())
        assertEquals(listOf(3, 2, 1, 0), launchCount.toList())
    }

    @Test
    fun review() {
        assertEquals(listOf("가", "다", "나", "라"), quizResume())
        assertEquals(listOf("시작", "하나 다음", "합 3"), quizSequence())
        assertEquals(listOf("0 물 올림", "0 빵 넣음", "3 빵 나옴", "5 물 끓음"), breakfast())
    }
}
