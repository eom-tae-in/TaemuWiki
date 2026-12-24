// 노트: 23-07_명시적_컨텍스트_인자
package preview.explicit

// region logger
class Logger(val name: String) {
    val lines = mutableListOf<String>()
    fun log(text: String) { lines += "[$name] $text" }
}

context(logger: Logger)
fun order(menu: String) = logger.log("주문 $menu")
// endregion

// region compare
fun implicitly(logger: Logger) = context(logger) { order("라떼") }

fun explicitly(logger: Logger) = order("라떼", logger = logger)
// endregion

// region partly
class Clock(val hour: Int)

context(logger: Logger, clock: Clock)
fun open(place: String) = logger.log("${clock.hour}시 $place 열어요")

context(logger: Logger, clock: Clock)
fun openAll() {
    open("본점")
    open("분점", clock = Clock(clock.hour + 1))
}
// endregion

// region ambiguous
class Kitchen(val name: String)
class Hall(val name: String)

context(kitchen: Kitchen) fun clean() = "${kitchen.name} 청소"
context(hall: Hall) fun clean() = "${hall.name} 청소"

context(k: Kitchen, h: Hall)
fun close(): List<String> = listOf(clean(kitchen = k), clean(hall = h))
// endregion
