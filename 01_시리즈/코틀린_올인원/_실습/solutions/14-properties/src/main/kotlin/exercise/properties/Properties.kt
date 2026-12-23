// 정답: 프로퍼티·규약·위임 (해설 해설_14_프로퍼티·규약·위임)
package exercise.properties

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Thermometer {
    var celsius: Int = 0
        set(value) {
            require(value >= -273) { "-273도보다 낮을 수 없어요: $value" }
            field = value
        }

    var fahrenheit: Int
        get() = celsius * 9 / 5 + 32
        set(value) {
            celsius = (value - 32) * 5 / 9
        }
}

class EventLog {
    val entries: List<String>
        field = mutableListOf()

    fun add(entry: String) {
        entries.add(entry)
    }
}

data class Vec(val x: Int, val y: Int) {
    operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)
    operator fun times(scale: Int): Vec = Vec(x * scale, y * scale)
    operator fun unaryMinus(): Vec = Vec(-x, -y)
    operator fun get(index: Int): Int = when (index) {
        0 -> x
        1 -> y
        else -> throw IndexOutOfBoundsException("0이나 1이어야 해요: $index")
    }
}

data class Booking(val guest: String, val room: String, val nights: Int)

fun label(booking: Booking): String = "${booking.room} · ${booking.guest} · ${booking.nights}박"

interface Catalog {
    fun find(id: Int): String?
    fun titles(): List<String>
    fun size(): Int
}

class CachedCatalog(private val inner: Catalog) : Catalog by inner {
    private val found = mutableMapOf<Int, String?>()

    override fun find(id: Int): String? {
        if (id !in found) found[id] = inner.find(id)
        return found[id]
    }
}

fun clamped(initial: Int, range: IntRange): ReadWriteProperty<Any?, Int> = object : ReadWriteProperty<Any?, Int> {
    private var stored = initial.coerceIn(range)

    override fun getValue(thisRef: Any?, property: KProperty<*>): Int = stored

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
        stored = value.coerceIn(range)
    }
}

class Mixer {
    var volume: Int by clamped(initial = 50, range = 0..100)
    var pitch: Int by clamped(initial = 99, range = -12..12)
}

class Dashboard(var name: String, private val load: () -> List<Int>) {
    val sales: List<Int> by lazy { load() }
    val total: Int get() = sales.sum()
    val title: String get() = "$name 의 매출"
}
