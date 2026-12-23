// 노트: 13-10_중첩_클래스와_inner_클래스
package core.classes

// region nested
class Bill(val id: Int, private val lines: List<Line>) {
    class Line(val menu: String, val price: Int)             // 바깥 객체와 상관없이 만든다

    val total: Int get() = lines.sumOf { it.price }
}
// endregion

// region inner
class Shelf(private val label: String) {
    private val books = mutableListOf<String>()

    inner class Cursor {
        private var index = 0
        fun next(): String? = books.getOrNull(index++)?.let { "$label: $it" }   // 바깥의 books와 label을 쓴다
    }

    fun add(title: String): Shelf {
        books += title
        return this
    }
}
// endregion

// region qualified-this
class Outer(val name: String) {
    inner class Inner(val name: String) {
        fun names(): List<String> = listOf(name, this.name, this@Outer.name)
    }
}
// endregion

// region state-holder
class Page(val text: String) {
    inner class Heavy { val length: Int get() = text.length }          // Page를 통째로 붙잡는다
    class Light(val length: Int)                                       // 필요한 값만 갖는다

    fun light(): Light = Light(text.length)
}
// endregion
