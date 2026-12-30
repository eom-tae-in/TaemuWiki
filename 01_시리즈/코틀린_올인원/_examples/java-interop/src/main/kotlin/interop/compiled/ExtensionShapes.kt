// 노트: 16-10_확장_함수의_JVM_컴파일(심화)
package interop.compiled

// region basic
fun String.firstWord(): String = substringBefore(' ')
val String.wordCount: Int get() = split(' ').size
fun String?.orDash(): String = this ?: "-"
fun <T : Any> List<T>.second(): T = this[1]
// endregion

// region member
class Printer(private val mark: String) {
    fun String.stamped(): String = "$mark$this"
    fun print(line: String): String = line.stamped()
}
// endregion

// region static-choice
open class Shape
class Circle : Shape()
fun Shape.label(): String = "도형"
fun Circle.label(): String = "원"
fun labelOf(shape: Shape): String = shape.label()
// endregion

// region receiver-lambda
fun buildNote(fill: StringBuilder.() -> Unit): String = StringBuilder().apply(fill).toString()
// endregion

// region context
class Clock(val hour: Int)
context(clock: Clock)
fun String.greeting(): String = if (clock.hour < 12) "좋은 아침, $this" else "안녕, $this"
// endregion
