// 노트: 13-12_클래스와_객체의_JVM_컴파일(심화)
package interop.compiled

// region data
data class Seat(val row: Int, val name: String)
// endregion

// region companion
class Ticket private constructor(val code: String) {
    companion object {
        const val PRICE = 9_000
        private var sold = 0
        fun issue(): Ticket {
            sold += 1
            return Ticket("T$sold")
        }
    }
}
// endregion

// region object
object Counter {
    private var count = 0
    fun next(): Int = ++count
}
// endregion

// region defaults
class Window(val width: Int = 80, val height: Int = 24) {
    fun resize(width: Int = this.width, height: Int = this.height): Window = Window(width, height)
    internal fun redraw() {}
}
fun wide(window: Window): Window = window.resize(width = 120)
// endregion

// region value
@JvmInline value class Isbn(val text: String)
fun find(isbn: Isbn): String = isbn.text
fun findMaybe(isbn: Isbn?): String? = isbn?.text
// endregion
