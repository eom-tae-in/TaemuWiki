// 실습: 코루틴 실전 (노트 34-99_코루틴_실전_복습, 안내 실습_34_코루틴_실전)
package exercise.practice

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import reactor.core.publisher.Flux

/** 고칠 수 없는 옛 라이브러리. 답이 올 때까지 스레드를 붙잡는다 */
fun interface OldStorage {
    fun count(menu: String): Int
}

/** 1. 어느 스레드에서 불러도 되게 감싼다. 연결이 세 개라서 한꺼번에 세 번까지만 묻는다 */
class Storage(private val old: OldStorage) {
    suspend fun count(menu: String): Int = TODO("1번 문제")
}

/** 2. limit 이하인 첫 가격을 준다. 없으면 null. 찾으면 구독을 끊어 나머지는 받지 않는다 */
suspend fun firstCheap(prices: Flux<Int>, limit: Int): Int? = TODO("2번 문제")

/** 3. 스코프를 받아 놓고 쓰지 않는다. 스코프가 취소되면 올리던 사진도 멈추게 고친다 */
class PhotoUploader(private val scope: CoroutineScope, private val upload: suspend (String) -> Unit) {
    @OptIn(DelicateCoroutinesApi::class)
    fun start(photo: String): Job = GlobalScope.launch { upload(photo) }
}

/** 4. 둘을 겹쳐서 부르고, 하나가 실패하면 다른 하나도 멈추게 고친다 */
@Suppress("DEPRECATION")
suspend fun page(user: suspend () -> String, news: suspend () -> String): String = coroutineScope {
    val name = async(Job()) { user() }.await()
    val first = async(Job()) { news() }.await()
    "$name: $first"
}

/** 5. 스레드가 하나뿐인 worker에서 불러도 멈추지 않게 고친다 */
class Theme(private val worker: CoroutineDispatcher, private val load: suspend () -> String) {
    suspend fun current(): String = runBlocking { withContext(worker) { load() } }
}
