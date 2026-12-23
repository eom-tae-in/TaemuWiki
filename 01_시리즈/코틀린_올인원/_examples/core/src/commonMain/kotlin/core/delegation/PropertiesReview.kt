// 노트: 14-99_프로퍼티·규약·위임_복습
package core.delegation

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

// region quiz-when
class QuizWhen(var base: Int) {
    val a = base * 2
    val b get() = base * 2
    val c by lazy { base * 2 }
}

fun quizWhen(): List<Int> {
    val quiz = QuizWhen(1)
    quiz.base = 5
    val first = listOf(quiz.a, quiz.b, quiz.c)
    quiz.base = 10
    return first + listOf(quiz.a, quiz.b, quiz.c)
}
// endregion

// region quiz-operators
data class Pt(val x: Int, val y: Int) {
    operator fun plus(other: Pt) = Pt(x + other.x, y + other.y)
    operator fun get(axis: Char) = if (axis == 'x') x else y
}

fun quizOperators(): List<Int> {
    var p = Pt(1, 2)
    val old = p
    p += Pt(10, 10)
    val (y, x) = p
    return listOf(old['x'], p['y'], x, y)
}
// endregion

// region settings
interface SettingStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

class MapStore : SettingStore {
    private val values = mutableMapOf<String, String>()
    override fun read(key: String): String? = values[key]
    override fun write(key: String, value: String) {
        values[key] = value
    }
}

class RecordingStore(private val inner: SettingStore) : SettingStore by inner {
    val writes: List<String>
        field = mutableListOf<String>()

    override fun write(key: String, value: String) {
        writes += "$key=$value"
        inner.write(key, value)
    }
}

class IntSetting(private val store: SettingStore, private val default: Int, private val allowed: IntRange) :
    ReadWriteProperty<Any?, Int> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Int =
        store.read(property.name)?.toIntOrNull() ?: default

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
        store.write(property.name, value.coerceIn(allowed).toString())
    }
}

class AppSettings(store: SettingStore) {
    var fontSize: Int by IntSetting(store, default = 14, allowed = 10..30)
    var volume: Int by IntSetting(store, default = 5, allowed = 0..10)
    val isLoud: Boolean get() = volume > 7
}
// endregion
