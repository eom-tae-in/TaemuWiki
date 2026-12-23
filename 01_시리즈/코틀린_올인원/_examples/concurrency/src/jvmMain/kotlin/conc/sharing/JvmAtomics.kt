// 노트: 32-02_원자적_연산_API와_선택_기준
@file:OptIn(ExperimentalAtomicApi::class)

package conc.sharing

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.LongAdder
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.asJavaAtomic
import kotlin.concurrent.atomics.asKotlinAtomic
import kotlin.concurrent.atomics.update

// region same-object
fun shareWithJava(): String {
    val seats = AtomicInt(10)
    val forJava: AtomicInteger = seats.asJavaAtomic()
    forJava.incrementAndGet()
    val back = forJava.asKotlinAtomic()
    return "${seats.load()}, 같은 객체: ${back === seats}"
}
// endregion

// region retry
/** 바꾸는 사이에 남이 끼어든 것처럼, 첫 번째 계산 안에서 값을 바꿔 본다 */
fun transformRunsTwice(): List<String> {
    val log = mutableListOf<String>()
    val seats = AtomicInt(10)
    seats.update { seen ->
        log += "계산: $seen"
        if (seen == 10) seats.store(50)
        seen - 1
    }
    return log + "결과: ${seats.load()}"
}
// endregion

// region adder
fun countWithAdder(threads: Int, times: Int): Long {
    val visitors = LongAdder()
    List(threads) { kotlin.concurrent.thread { repeat(times) { visitors.increment() } } }.forEach { it.join() }
    return visitors.sum()
}
// endregion
