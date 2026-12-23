// 노트: 12-09_fun_interface와_SAM_변환
package core.functions

import java.util.concurrent.Callable
import java.util.concurrent.Executors

// region java-sam
fun javaSam(): List<Any> {
    val log = mutableListOf<String>()
    val task = Runnable { log += "실행" }                 // 자바 인터페이스도 람다로 만든다
    task.run()

    val byLength = Comparator<String> { a, b -> a.length - b.length }
    val sorted = listOf("코틀린", "고", "자바").sortedWith(byLength)

    val pool = Executors.newSingleThreadExecutor()
    val answer = pool.submit(Callable { 6 * 7 }).get()    // 어느 인터페이스인지 이름을 적어 고른다
    pool.shutdown()
    return listOf(log.single(), sorted, answer)
}
// endregion
