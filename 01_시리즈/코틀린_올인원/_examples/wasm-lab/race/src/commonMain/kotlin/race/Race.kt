package race

import kotlin.time.DurationUnit
import kotlin.time.measureTime

// region race
/** 일곱 번 돌려 가운데 값을 본다. 처음 몇 번은 엔진이 준비 중이다 */
fun middleMillis(work: () -> Any): Int =
    List(7) { measureTime { work() } }.sorted()[3]
        .toDouble(DurationUnit.MILLISECONDS).toInt()

fun main() {
    println("Int   ${middleMillis { intWork() }}ms")
    println("Long  ${middleMillis { longWork() }}ms")
    println("객체  ${middleMillis { treeWork() }}ms")
    println("목록  ${middleMillis { listWork() }}ms")
    println("글자  ${middleMillis { textWork() }}ms")
}
// endregion
