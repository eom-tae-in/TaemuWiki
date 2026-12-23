// 정답: 코루틴 테스트와 디버깅 (안내 실습_33_코루틴_테스트, 해설 해설_33_코루틴_테스트)
@file:OptIn(ExperimentalCoroutinesApi::class)

package exercise.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.withContext
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class Offline : Exception("연결이 끊겼어요")

/** action을 세 번까지 부른다. Offline이면 1초, 그다음은 2초를 쉰다. 세 번째도 실패하면 Offline을 던진다 */
fun interface Retry {
    suspend fun run(action: suspend () -> String): String
}

/** 1. Retry가 위의 약속을 지키는지 확인한다 */
suspend fun TestScope.checkRetry(retry: Retry) {
    val start = currentTime
    val triedAt = mutableListOf<Long>()
    val answer = retry.run {
        triedAt += currentTime - start
        if (triedAt.size < 3) throw Offline() else "주문 완료"
    }
    assertEquals("주문 완료", answer)
    assertEquals(listOf(0L, 1_000L, 3_000L), triedAt)

    var tries = 0
    assertFailsWith<Offline> { retry.run { tries++; throw Offline() } }
    assertEquals(3, tries)
}

/** 30초마다 save를 부른다. 첫 저장은 30초에 한다. 스코프가 취소될 때까지 끝나지 않는다 */
fun interface AutoSave {
    fun startIn(scope: CoroutineScope, save: () -> Unit)
}

/** 2. AutoSave가 위의 약속을 지키는지 확인한다. 이 함수가 끝나면 테스트도 끝나야 한다 */
fun TestScope.checkAutoSave(autoSave: AutoSave) {
    val start = currentTime
    val savedAt = mutableListOf<Long>()
    autoSave.startIn(backgroundScope) { savedAt += currentTime - start }
    advanceTimeBy(90.seconds)
    runCurrent()
    assertEquals(listOf(30_000L, 60_000L, 90_000L), savedAt)
}

/** 3. 영수증을 만든다. 시험할 때 가상 시간을 쓸 수 있게 고친다. 평소에는 Dispatchers.Default에서 돈다 */
class Receipt(private val worker: CoroutineDispatcher = Dispatchers.Default) {
    suspend fun print(menu: String): String = withContext(worker) {
        delay(3.seconds)
        "$menu 영수증"
    }
}

/** 3. Receipt를 테스트의 시계로 도는 것으로 만든다 */
fun TestScope.receiptForTest(): Receipt = Receipt(StandardTestDispatcher(testScheduler))

/** 4. 지금부터 source에서 나오는 값을 모으는 목록. 값이 나오면 바로 담기고, 테스트가 끝나는 것을 막지 않는다 */
fun <T> TestScope.record(source: Flow<T>): List<T> {
    val values = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { source.toList(values) }
    return values
}

/** 300ms 동안 글자가 그대로면 find를 부른다. 앞에서 찾은 것과 같은 말은 다시 찾지 않는다 */
fun interface Search {
    fun results(typed: Flow<String>, find: suspend (String) -> String): Flow<String>
}

/** 5. Search가 위의 약속을 지키는지 확인한다 */
suspend fun TestScope.checkSearch(search: Search) {
    val typed = flow {
        emit("커")
        delay(250.milliseconds)
        emit("홍차")
        delay(350.milliseconds)
        emit("커피")
        delay(350.milliseconds)
        emit("커피콩")
        delay(100.milliseconds)
        emit("커피")
        delay(1.seconds)
    }
    val asked = mutableListOf<String>()
    val results = search.results(typed) { asked += it; "$it 결과" }.toList()
    assertEquals(listOf("홍차", "커피"), asked)
    assertEquals(listOf("홍차 결과", "커피 결과"), results)
}
