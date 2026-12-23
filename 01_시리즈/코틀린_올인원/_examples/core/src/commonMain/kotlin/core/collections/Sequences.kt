// 시퀀스와 지연 평가 (노트 18-09_시퀀스와_지연_평가)
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.collections

// region smallest
fun listOrder(log: MutableList<String>): List<Int> =
    listOf(1, 2, 3, 4)
        .map { log += "두 배 $it"; it * 2 }
        .filter { log += "고르기 $it"; it > 2 }
        .take(2)

fun sequenceOrder(log: MutableList<String>): List<Int> =
    listOf(1, 2, 3, 4).asSequence()
        .map { log += "두 배 $it"; it * 2 }
        .filter { log += "고르기 $it"; it > 2 }
        .take(2)
        .toList()
// endregion

// region nothing-yet
fun nothingYet(log: MutableList<String>): Sequence<Int> = sequenceOf(1, 2, 3).map { log += "계산 $it"; it * 10 }
// endregion

// region generate
fun powersOfTwo(limit: Int): List<Int> = generateSequence(1) { it * 2 }.takeWhile { it <= limit }.toList()

fun digits(number: Int): List<Int> = generateSequence(number) { rest -> (rest / 10).takeIf { it > 0 } }.map { it % 10 }.toList()
// endregion

// region builder
fun fibonacci(): Sequence<Int> = sequence {
    var pair = 0 to 1
    while (true) {
        yield(pair.first)
        pair = pair.second to pair.first + pair.second
    }
}
// endregion

// region builder-order
fun builderOrder(): List<String> {
    val log = mutableListOf<String>()
    val numbers = sequence {
        log += "첫 줄"
        yield(1)
        log += "1과 2 사이"
        yield(2)
        log += "마지막 줄"
    }
    log += "만들기만 함"
    val iterator = numbers.iterator()
    log += "받음 ${iterator.next()}"
    log += "받음 ${iterator.next()}"
    return log
}
// endregion

// region stateful
fun sortedNeedsAll(log: MutableList<String>): Int =
    sequenceOf(3, 1, 2).onEach { log += "꺼냄 $it" }.sorted().onEach { log += "보냄 $it" }.first()
// endregion

// region twice
fun computedTwice(): Int {
    var calls = 0
    val numbers = sequenceOf(1, 2, 3).map { calls++; it }
    numbers.sum()
    numbers.count()
    return calls
}
// endregion
