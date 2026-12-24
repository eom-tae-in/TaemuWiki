// 노트: 62-11. 부모의 검사가 아직 비어 있는 자식을 본다.
package cases

// region base
abstract class Discount {
    abstract val name: String
    abstract val percent: Int

    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
        require(name.isNotBlank()) { "이름이 비었어요" }
    }

    fun apply(price: Int): Int = price - price * percent / 100
}
// endregion

// region children
/** 지난달부터 있던 할인 */
class MorningDiscount : Discount() {
    override val name get() = "아침 할인"
    override val percent get() = 10
}

/** 오늘 더한 할인 */
class LunchDiscount : Discount() {
    override val name = "점심 할인"
    override val percent = 20
}
// endregion

// region silent
abstract class PercentOnly {
    abstract val percent: Int

    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
    }
}

class Mistyped : PercentOnly() {
    override val percent = 200
}
// endregion

// region fixed
abstract class CheckedDiscount(val name: String, val percent: Int) {
    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
        require(name.isNotBlank()) { "이름이 비었어요" }
    }
}

class CheckedMorning : CheckedDiscount(name = "아침 할인", percent = 10)
class CheckedLunch : CheckedDiscount(name = "점심 할인", percent = 20)
class CheckedMistyped : CheckedDiscount(name = "점심 할인", percent = 200)
// endregion
