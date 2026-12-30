// 노트: 23-06_문맥_기반_이름_해석
package preview.context

// region size
enum class Size { SMALL, LARGE }

fun price(size: Size): Int = when (size) {
    SMALL -> 3000
    LARGE -> 4000
}

fun recommend(people: Int): Size = if (people > 2) LARGE else SMALL
// endregion

// region places
val usual: Size = SMALL
val bill = price(LARGE)
val same = usual == SMALL
val options: List<Size> = listOf(SMALL, LARGE)
// endregion

// region sealed
sealed interface Delivery {
    data object Waiting : Delivery
    class Moving(val place: String) : Delivery
}

fun text(delivery: Delivery): String = when (delivery) {
    Waiting -> "준비 중"
    is Moving -> "${delivery.place} 지나는 중"
}
// endregion

// region companion
class Color(val code: String) {
    companion object {
        val Red = Color("#f00")
    }
}

fun paint(color: Color): String = "칠하기 ${color.code}"

val painted = paint(Red)
// endregion
