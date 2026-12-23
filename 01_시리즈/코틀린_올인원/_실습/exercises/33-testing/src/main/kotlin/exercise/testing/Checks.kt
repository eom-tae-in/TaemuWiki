// 실습: 코루틴 테스트와 디버깅 (노트 33-99_코루틴_테스트와_디버깅_복습, 안내 실습_33_코루틴_테스트)
// check로 시작하는 함수는 여러분이 쓰는 테스트예요. 맞는 코드는 통과시키고, 틀린 코드에는 AssertionError를 던져요.
package exercise.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

class Offline : Exception("연결이 끊겼어요")

/** action을 세 번까지 부른다. Offline이면 1초, 그다음은 2초를 쉰다. 세 번째도 실패하면 Offline을 던진다 */
fun interface Retry {
    suspend fun run(action: suspend () -> String): String
}

/** 1. Retry가 위의 약속을 지키는지 확인한다 */
suspend fun TestScope.checkRetry(retry: Retry): Unit = TODO("1번 문제")

/** 30초마다 save를 부른다. 첫 저장은 30초에 한다. 스코프가 취소될 때까지 끝나지 않는다 */
fun interface AutoSave {
    fun startIn(scope: CoroutineScope, save: () -> Unit)
}

/** 2. AutoSave가 위의 약속을 지키는지 확인한다. 이 함수가 끝나면 테스트도 끝나야 한다 */
fun TestScope.checkAutoSave(autoSave: AutoSave): Unit = TODO("2번 문제")

/** 3. 영수증을 만든다. 시험할 때 가상 시간을 쓸 수 있게 고친다. 평소에는 Dispatchers.Default에서 돈다 */
class Receipt {
    suspend fun print(menu: String): String = withContext(Dispatchers.Default) {
        delay(3.seconds)
        "$menu 영수증"
    }
}

/** 3. Receipt를 테스트의 시계로 도는 것으로 만든다 */
fun TestScope.receiptForTest(): Receipt = TODO("3번 문제")

/** 4. 지금부터 source에서 나오는 값을 모으는 목록. 값이 나오면 바로 담기고, 테스트가 끝나는 것을 막지 않는다 */
fun <T> TestScope.record(source: Flow<T>): List<T> = TODO("4번 문제")

/** 300ms 동안 글자가 그대로면 find를 부른다. 앞에서 찾은 것과 같은 말은 다시 찾지 않는다 */
fun interface Search {
    fun results(typed: Flow<String>, find: suspend (String) -> String): Flow<String>
}

/** 5. Search가 위의 약속을 지키는지 확인한다 */
suspend fun TestScope.checkSearch(search: Search): Unit = TODO("5번 문제")
