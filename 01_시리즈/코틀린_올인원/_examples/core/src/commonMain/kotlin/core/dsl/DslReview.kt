// 노트: 21-99_DSL과_타입_안전_빌더_복습
package core.dsl

// region review
@DslMarker
annotation class AlarmDsl

data class Alarm(val time: String, val days: List<String>, val label: String)

@AlarmDsl
class Alarms internal constructor() {
    private val alarms = mutableListOf<Alarm>()

    infix fun String.rings(block: AlarmDetail.() -> Unit) {
        require(alarms.none { it.time == this }) { "$this 알람이 두 번 있어요" }
        alarms += AlarmDetail(this).apply(block).build()
    }

    internal fun build(): List<Alarm> = alarms.toList()
}
// endregion

// region review-detail
@AlarmDsl
class AlarmDetail internal constructor(private val time: String) {
    private val days = mutableListOf<String>()
    var label: String = "알람"

    operator fun String.unaryPlus() { days += this }

    internal fun build(): Alarm = Alarm(time, days.toList(), label)
}

fun alarms(block: Alarms.() -> Unit): List<Alarm> = Alarms().apply(block).build()
// endregion

// region review-use
val morning: List<Alarm> = alarms {
    "07:00" rings {
        +"월"
        +"화"
        label = "출근"
    }
    "09:30" rings { +"토" }
}
// endregion
