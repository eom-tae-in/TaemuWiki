// 노트: 13-09_object와_companion_object
package core.classes

// region singleton
object ReceiptNumbers {
    private var last = 0
    fun next(): Int {
        last += 1
        return last
    }
}
// endregion

// region first-access
val objectLog = mutableListOf<String>()

object Catalog {
    init { objectLog += "Catalog 준비" }
    val menus = listOf("라테", "모카")
}

fun firstAccess(): List<String> {
    objectLog += "시작"
    val count = Catalog.menus.size                          // 처음 쓰는 순간 만들어진다
    objectLog += "메뉴 $count"
    objectLog += "다시 ${Catalog.menus.first()}"             // 두 번째는 만들지 않는다
    return objectLog
}
// endregion

// region companion
class User private constructor(val id: Int, val name: String) {
    companion object {
        const val MAX_NAME = 10
        private var nextId = 1

        fun create(name: String): User = User(nextId++, name.take(MAX_NAME))
    }
}
// endregion

// region companion-is-object
interface Parser<T> {
    fun parse(text: String): T?
}

class Color(val rgb: Int) {
    companion object : Parser<Color> {
        override fun parse(text: String): Color? = text.removePrefix("#").toIntOrNull(16)?.let(::Color)
    }
}

fun <T> parseAll(texts: List<String>, parser: Parser<T>): List<T> = texts.mapNotNull(parser::parse)

fun companionAsValue(): List<Int> = parseAll(listOf("#ff0000", "빨강", "#0000ff"), Color).map { it.rgb }
// endregion

// region object-expression
interface ClickListener {
    fun onClick(x: Int)
    fun onDoubleClick(x: Int) {}
}

fun objectExpression(): List<String> {
    val log = mutableListOf<String>()
    val listener = object : ClickListener {
        private var count = 0
        override fun onClick(x: Int) {
            count += 1
            log += "${count}번째 클릭 $x"
        }
    }
    listener.onClick(10)
    listener.onClick(20)
    listener.onDoubleClick(0)
    return log
}

fun localShape(): Int {
    val size = object {                                     // 이름 없는 묶음
        val width = 3
        val height = 4
    }
    return size.width * size.height
}
// endregion

// region data-object
object PlainEnd
data object End
// endregion
