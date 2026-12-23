// 노트: 13-10_중첩_클래스와_inner_클래스
package core.classes.errors

// region nested-rules
class Shelf(private val label: String) {
    class Card {
        fun text(): String = label // ❌ 컴파일 오류(INACCESSIBLE_OUTER_CLASS_RECEIVER)
    }
    inner class Cursor
}

val cursor = Shelf.Cursor() // ❌ 컴파일 오류(INNER_CLASS_CONSTRUCTOR_NO_RECEIVER)
// endregion
