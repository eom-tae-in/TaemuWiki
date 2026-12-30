// 정답: 코루틴 실전 (노트 34-99_코루틴_실전_복습, 안내 실습_34_코루틴_실전, 해설 해설_34_코루틴_실전)
package exercise.practice

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.withContext
import reactor.core.publisher.Flux

/** 고칠 수 없는 옛 라이브러리. 답이 올 때까지 스레드를 붙잡는다 */
fun interface OldStorage {
    fun count(menu: String): Int
}

/** 1. 어느 스레드에서 불러도 되게 감싼다. 연결이 세 개라서 한꺼번에 세 번까지만 묻는다 */
class Storage(private val old: OldStorage) {
    private val worker = Dispatchers.IO.limitedParallelism(3)

    suspend fun count(menu: String): Int = withContext(worker) { old.count(menu) }
}

/** 2. limit 이하인 첫 가격을 준다. 없으면 null. 찾으면 구독을 끊어 나머지는 받지 않는다 */
suspend fun firstCheap(prices: Flux<Int>, limit: Int): Int? = prices.asFlow().firstOrNull { it <= limit }

/** 3. 스코프가 취소되면 올리던 사진도 멈춘다 */
class PhotoUploader(private val scope: CoroutineScope, private val upload: suspend (String) -> Unit) {
    fun start(photo: String): Job = scope.launch { upload(photo) }
}

/** 4. 둘을 겹쳐서 부르고, 하나가 실패하면 다른 하나도 멈춘다 */
suspend fun page(user: suspend () -> String, news: suspend () -> String): String = coroutineScope {
    val name = async { user() }
    val first = async { news() }
    "${name.await()}: ${first.await()}"
}

/** 5. 스레드가 하나뿐인 worker에서 불러도 멈추지 않는다 */
class Theme(private val worker: CoroutineDispatcher, private val load: suspend () -> String) {
    suspend fun current(): String = withContext(worker) { load() }
}
