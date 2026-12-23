// 노트: 34-01_플랫폼별_코루틴_연동
package conc.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.future.future
import java.util.concurrent.CompletableFuture

// region future
/** 자바가 부를 수 있게 퓨처로 내줘요 */
class MenuForJava(private val scope: CoroutineScope, private val load: suspend () -> List<String>) {
    fun loadAsync(): CompletableFuture<List<String>> = scope.future { load() }
}

/** 자바 라이브러리가 준 퓨처를 기다려요 */
suspend fun firstMenu(answer: CompletableFuture<List<String>>): String = answer.await().first()
// endregion
