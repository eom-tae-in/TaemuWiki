package cafe

import java.time.LocalTime

// region jvm
fun main() {
    val opened = LocalTime.of(9, 0)
    var clock = opened
    val line = Line { clock.toSecondOfDay() / 60 }

    line.take(number = 1, menu = "라떼")
    clock = opened.plusMinutes(12)
    line.take(number = 2, menu = "모카")
    println("늦은 번호 ${line.late()}")
}
// endregion
