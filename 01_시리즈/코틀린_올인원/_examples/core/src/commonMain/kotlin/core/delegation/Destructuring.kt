// 노트: 14-05_구조_분해_선언
package core.delegation

// region smallest
data class Weather(val city: String, val celsius: Int, val rain: Boolean)

fun smallestDestructuring(): String {
    val (city, celsius) = Weather("부산", 21, false)        // 뒤의 것은 안 꺼내도 된다
    return "$city ${celsius}도"
}
// endregion

// region places
fun places(): List<String> {
    val prices = mapOf("라테" to 4_500, "모카" to 5_000)
    val fromLoop = mutableListOf<String>()
    for ((menu, price) in prices) fromLoop += "$menu $price"

    val fromLambda = prices.map { (menu, price) -> "$menu ${price / 1_000}천" }
    val (_, _, rain) = Weather("서울", 3, true)              // 필요 없는 자리는 밑줄
    val (large, small) = listOf(3, 9, 6).partition { it > 5 }
    return fromLoop + fromLambda + "비 $rain" + "$large $small"
}
// endregion

// region custom-component
class Clock(private val totalMinutes: Int) {
    operator fun component1(): Int = totalMinutes / 60
    operator fun component2(): Int = totalMinutes % 60
}

fun customComponent(): String {
    val (hours, minutes) = Clock(135)
    return "${hours}시간 ${minutes}분"
}
// endregion

// region order-trap
data class Person(val firstName: String, val lastName: String)

fun orderTrap(): String {
    val (lastName, firstName) = Person("다온", "엄")         // 이름이 아니라 순서로 들어간다
    return "성 $lastName, 이름 $firstName"
}
// endregion

// region by-name
fun byName(): String {
    (val lastName, val given = firstName) = Person("다온", "엄")   // 프로퍼티 이름으로 꺼낸다
    return "성 $lastName, 이름 $given"
}

fun byPosition(): String {
    val [first, second] = Person("다온", "엄")                     // 대괄호는 언제나 자리로 꺼낸다
    return "첫째 $first, 둘째 $second"
}
// endregion

// region skipped-component
class Loud(private val log: MutableList<String>) {
    operator fun component1(): Int = 1.also { log += "component1" }
    operator fun component2(): Int = 2.also { log += "component2" }
}

fun skippedComponent(): List<String> {
    val log = mutableListOf<String>()
    val (_, second) = Loud(log)
    log += "값 $second"
    return log
}
// endregion
