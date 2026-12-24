// 노트: 23-02_companion_블록과_확장
package preview.companion

import java.time.LocalDate

// region block
class Temperature(val celsius: Double) {
    companion {
        val Freezing: Temperature = Temperature(0.0)

        fun fromFahrenheit(value: Double) = Temperature((value - 32) * 5 / 9)
    }
}
// endregion

// region extension
companion fun LocalDate.christmas(year: Int): LocalDate = LocalDate.of(year, 12, 25)

companion val Temperature.Boiling: Temperature get() = Temperature(100.0)
// endregion

// region both
class Menu {
    companion {
        fun first() = "블록의 first"
    }

    companion object {
        fun first() = "객체의 first"
        fun second() = "객체의 second"
    }
}

fun whoAnswers() = listOf(Menu.first(), Menu.second(), Menu.Companion.first())
// endregion

// region order
val openingLog = mutableListOf<String>()

class Shop {
    init { openingLog += "가게 만들기" }

    companion {
        val sign: String = "간판".also { openingLog += "블록의 sign" }
    }
}

companion fun Shop.hours(): String = "9시부터"
// endregion
