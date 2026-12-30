// 실습: 프로퍼티·규약·위임 (노트 14-99_프로퍼티·규약·위임_복습, 안내 실습_14_프로퍼티·규약·위임)
package exercise.properties

import kotlin.properties.ReadWriteProperty

/**
 * 1. 온도계. celsius는 -273보다 낮을 수 없다(IllegalArgumentException, 값은 그대로 남는다).
 * fahrenheit는 따로 저장하지 않는다. 읽으면 celsius * 9 / 5 + 32, 쓰면 celsius가 (값 - 32) * 5 / 9로 바뀐다.
 */
class Thermometer {
    var celsius: Int = 0
    var fahrenheit: Int = 32
}

/** 2. entries는 밖에서 List로만 보이고, 한 번 받아 둔 목록에도 새 기록이 보인다. 목록의 프로퍼티는 하나만 둔다 */
class EventLog {
    val entries: List<String> get() = TODO("2번 문제")
    fun add(entry: String): Unit = TODO("2번 문제")
}

/** 3. 더하기, 정수배, 부호 바꾸기, v[0]은 x이고 v[1]은 y(다른 자리는 IndexOutOfBoundsException) */
data class Vec(val x: Int, val y: Int) {
    operator fun plus(other: Vec): Vec = TODO("3번 문제")
    operator fun times(scale: Int): Vec = TODO("3번 문제")
    operator fun unaryMinus(): Vec = TODO("3번 문제")
    operator fun get(index: Int): Int = TODO("3번 문제")
}

data class Booking(val guest: String, val room: String, val nights: Int)

/** 4. 버그 고치기. label(Booking("다온", "302호", 2))가 "302호 · 다온 · 2박"이 되게 한다 */
fun label(booking: Booking): String {
    val (room, guest, nights) = booking
    return "$room · $guest · ${nights}박"
}

interface Catalog {
    fun find(id: Int): String?
    fun titles(): List<String>
    fun size(): Int
}

/** 5. find만 기억해 둔다. 같은 id는 inner에게 한 번만 묻는다(없다는 답 null도 기억한다). 나머지는 그대로 맡긴다 */
class CachedCatalog(private val inner: Catalog) : Catalog by inner

/** 6. 범위를 벗어난 값을 넣으면 가까운 끝으로 맞추는 대리 객체. 처음 값도 맞춘다 */
fun clamped(initial: Int, range: IntRange): ReadWriteProperty<Any?, Int> = TODO("6번 문제")

class Mixer {
    var volume: Int by clamped(initial = 50, range = 0..100)
    var pitch: Int by clamped(initial = 99, range = -12..12)
}

/** 7. load는 비싸다. 만들 때는 부르지 않고, 몇 번을 읽어도 한 번만 부른다. title은 name이 바뀌면 따라 바뀐다 */
class Dashboard(var name: String, private val load: () -> List<Int>) {
    val sales: List<Int> get() = load()
    val total: Int get() = sales.sum()
    val title: String = "$name 의 매출"
}
