// 노트: 12-08_고차_함수. 시각화 V05가 이 파일의 영역을 쓴다.
package core.functions

// region call-now
fun cook(menu: String, log: MutableList<String>, season: (String) -> String): String {
    log += "$menu 볶기"
    val seasoned = season(menu)                  // 여기서 람다가 실행된다
    log += "그릇에 담기"
    return seasoned
}

fun dinner(): List<String> {
    val log = mutableListOf<String>()
    val dish = cook("볶음밥", log) { menu ->
        log += "간 맞추기"
        "매콤한 $menu"
    }
    log += "완성: $dish"
    return log
}
// endregion

// region call-later
class Doorbell {
    private val listeners = mutableListOf<(String) -> Unit>()

    fun onRing(listener: (String) -> Unit) {
        listeners += listener                    // 부르지 않고 넣어 두기만 한다
    }

    fun ring(visitor: String) {
        for (listener in listeners) listener(visitor)
    }
}

fun afternoon(): List<String> {
    val log = mutableListOf<String>()
    val bell = Doorbell()
    bell.onRing { visitor -> log += "$visitor 맞이하기" }
    log += "낮잠"
    bell.ring("택배 기사")
    return log
}
// endregion

// region how-many-times
fun callCounts(): List<Int> {
    var calls = 0
    val action = { calls += 1 }
    val counts = mutableListOf<Int>()

    if (false) action()
    counts += calls                              // 안 불릴 수도 있고
    repeat(3) { action() }
    counts += calls                              // 여러 번 불릴 수도 있다
    return counts
}
// endregion

// region own-hof
fun <T> firstMatch(items: List<T>, matches: (T) -> Boolean): T? {
    for (item in items) {
        if (matches(item)) return item
    }
    return null
}

fun retry(times: Int, attempt: (Int) -> Boolean): Int? {
    for (n in 1..times) {
        if (attempt(n)) return n
    }
    return null
}
// endregion

// region compose
fun <A, B, C> compose(first: (A) -> B, second: (B) -> C): (A) -> C = { input -> second(first(input)) }

fun composed(): List<Any> {
    val trimmedLength = compose(String::trim, String::length)
    val parity = compose(trimmedLength) { if (it % 2 == 0) "짝수" else "홀수" }
    return listOf(trimmedLength("  코틀린 "), parity("  코틀린 "))
}
// endregion

// region around
fun <T> logged(name: String, log: MutableList<String>, block: () -> T): T {
    log += "$name 시작"
    try {
        return block()
    } finally {
        log += "$name 끝"                        // 예외가 나도 남긴다
    }
}
// endregion

// region pipeline
data class Sale(val menu: String, val price: Int, val refunded: Boolean)

fun revenueByMenu(sales: List<Sale>): Map<String, Int> = sales
    .filterNot { it.refunded }
    .groupBy { it.menu }
    .mapValues { (_, items) -> items.sumOf { it.price } }
// endregion
