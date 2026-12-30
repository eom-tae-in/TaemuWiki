// 노트: 14-07_위임_프로퍼티 — 시각화 V09가 이 파일을 쓴다
package core.delegation

import kotlin.properties.ReadOnlyProperty
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

// region smallest
class Trimmed(private var stored: String = "") {
    operator fun getValue(owner: Any?, property: KProperty<*>): String = stored
    operator fun setValue(owner: Any?, property: KProperty<*>, value: String) {
        stored = value.trim()
    }
}

class SignUpForm {
    var name: String by Trimmed()
    var email: String by Trimmed()
}
// endregion

// region trace
class Traced(private var stored: Int, private val log: MutableList<String>) {
    operator fun getValue(owner: Any?, property: KProperty<*>): Int {
        log += "getValue(${property.name})"
        return stored
    }

    operator fun setValue(owner: Any?, property: KProperty<*>, value: Int) {
        log += "setValue(${property.name}, $value)"
        stored = value
    }
}

class Player(log: MutableList<String>) {
    var score: Int by Traced(0, log)
}

fun tracePlayer(): List<String> {
    val log = mutableListOf<String>()
    val player = Player(log)
    player.score = 10
    log += "점수 ${player.score}"
    return log
}
// endregion

// region lazy-trace
class Report(private val log: MutableList<String>) {
    val summary: String by lazy {
        log += "계산"
        "합계 42"
    }
}

fun traceLazy(): List<String> {
    val log = mutableListOf<String>()
    val report = Report(log)
    log += "만들었다"
    log += report.summary
    log += report.summary
    return log
}
// endregion

// region interfaces
fun atLeast(minimum: Int, initial: Int = minimum): ReadWriteProperty<Any?, Int> =
    object : ReadWriteProperty<Any?, Int> {
        private var stored = initial
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int = stored
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            require(value >= minimum) { "${property.name}은(는) $minimum 이상이어야 해요: $value" }
            stored = value
        }
    }

val shout = ReadOnlyProperty<Any?, String> { _, property -> property.name.uppercase() }

class GameSettings {
    var players: Int by atLeast(2)
    var rounds: Int by atLeast(1, initial = 3)
    val title: String by shout
}
// endregion

// region local
fun localDelegate(needed: Boolean, log: MutableList<String>): Int {
    val heavy by lazy {
        log += "무거운 계산"
        42
    }
    return if (needed) heavy + heavy else 0
}
// endregion
