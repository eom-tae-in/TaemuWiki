// 노트: 28-07_코루틴으로_본_sequence_빌더
package conc.internals

// region take-turns
fun passingPlates(): List<String> {
    val log = mutableListOf<String>()
    val plates = sequence {
        log += "주방: 첫 접시"
        yield("국")
        log += "주방: 둘째 접시"
        yield("밥")
        log += "주방: 문 닫음"
    }
    log += "손님: 앉음"
    for (plate in plates) log += "손님: $plate 먹음"
    return log
}
// endregion

// region fibonacci
val fibonacci: Sequence<Long> = sequence {
    var current = 0L
    var next = 1L
    while (true) {
        yield(current)
        val sum = current + next
        current = next
        next = sum
    }
}
// endregion

// region folder
class Folder(val name: String, val children: List<Folder> = emptyList())

fun Folder.walk(): Sequence<String> = sequence {
    yield(name)
    for (child in children) yieldAll(child.walk())
}
// endregion

// region left-open
fun leftOpen(): List<String> {
    val log = mutableListOf<String>()
    val lines = sequence {
        log += "열기"
        try {
            yield("첫 줄")
            yield("둘째 줄")
        } finally {
            log += "닫기"
        }
    }
    log += lines.first()
    return log
}
// endregion

// region helper
suspend fun SequenceScope<Int>.countDown(from: Int) {
    for (number in from downTo 1) yield(number)
}

val launchCount: Sequence<Int> = sequence {
    countDown(from = 3)
    yield(0)
}
// endregion
