// 노트: 16-06_스코프_함수
package core.extensions

// region person
data class Traveler(val name: String, var city: String = "", var bags: Int = 0) {
    fun pack() {
        bags++
    }
}
// endregion

// region five
fun fiveResults(): List<Any> {
    val byLet: Int = "다온".let { it.length }
    val byRun: Int = "다온".run { length }
    val byWith: Int = with("다온") { length }
    val byApply: Traveler = Traveler("다온").apply { city = "부산" }
    val byAlso: Traveler = Traveler("하람").also { it.city = "제주" }
    return listOf(byLet, byRun, byWith, byApply.city, byAlso.city)
}
// endregion

// region let
fun greetingFor(nickname: String?): String = nickname?.let { "안녕, $it" } ?: "안녕하세요"
// endregion

// region apply-also
fun prepare(log: MutableList<String>): Traveler =
    Traveler("다온")
        .apply {
            city = "부산"
            pack()
        }
        .also { log += "준비 끝: ${it.city}, 가방 ${it.bags}개" }
// endregion

// region run-with
class Receipt(val items: List<Int>, val discount: Int)

fun totalOf(receipt: Receipt): Int = with(receipt) { items.sum() - discount }

val limit: Int = run {
    val base = 10
    base * 3
}
// endregion

// region take-if
fun parsePort(text: String): Int = text.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8080

fun visibleName(name: String): String = name.takeUnless { it.isBlank() } ?: "이름 없음"
// endregion

// region let-else-trap
fun trap(name: String?, log: MutableList<String>): String? =
    name?.let {
        log += "찾음 $it"
        null
    } ?: "없음".also { log += "없음 쪽도 실행됨" }
// endregion

// region nested
fun confusing(first: Traveler?, second: Traveler?): String? =
    first?.let { it.city.takeIf { it.isNotBlank() }?.let { city -> second?.let { "$city → ${it.city}" } } }

fun clear(first: Traveler?, second: Traveler?): String? {
    if (first == null || second == null) return null
    if (first.city.isBlank()) return null
    return "${first.city} → ${second.city}"
}
// endregion

// region shadowing
fun shadowing(): Traveler {
    val city = "서울"
    return Traveler("다온").apply { this.city = city }
}
// endregion
