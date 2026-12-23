// 노트: 16-07_컨텍스트_매개변수
package core.extensions

// region logger
interface Logger {
    fun add(message: String)
}

class MemoryLogger : Logger {
    val lines = mutableListOf<String>()

    override fun add(message: String) {
        lines += message
    }
}
// endregion

// region passing-everywhere
class Orders {
    fun place(menu: String, logger: Logger) {
        check(menu, logger)
        store(menu, logger)
    }

    private fun check(menu: String, logger: Logger) = logger.add("확인 $menu")

    private fun store(menu: String, logger: Logger) = logger.add("저장 $menu")
}
// endregion

// region smallest
context(logger: Logger)
fun save(menu: String) {
    logger.add("저장 $menu")
}

fun saveExample(): List<String> {
    val logger = MemoryLogger()
    context(logger) {
        save("라테")
        save("모카")
    }
    return logger.lines
}
// endregion

// region flows-through
context(logger: Logger)
fun placeOrder(menu: String) {
    logger.add("주문 $menu")
    save(menu)
}

context(_: Logger)
fun placeAll(menus: List<String>) {
    for (menu in menus) placeOrder(menu)
    contextOf<Logger>().add("모두 ${menus.size}건")
}
// endregion

// region sources
class Counter(logger: Logger) : Logger by logger {
    fun close() = save("마감")
}

fun threeSources(): List<String> {
    val logger = MemoryLogger()
    context(logger) { save("context") }
    with(logger) { save("with") }
    Counter(logger).close()
    return logger.lines
}
// endregion

// region property
class Won(val digits: Boolean)

context(style: Won)
val Int.asPrice: String
    get() = if (style.digits) "${this}원" else "${this / 1_000}천 원"

fun priceExamples(): List<String> =
    listOf(true, false).map { digits -> context(Won(digits)) { 4_000.asPrice } }
// endregion

// region function-type
fun <T> logged(block: context(Logger) () -> T): Pair<T, List<String>> {
    val logger = MemoryLogger()
    val result = block(logger)
    return result to logger.lines
}

fun functionTypeExample(): Pair<Int, List<String>> = logged {
    placeAll(listOf("라테"))
    1
}
// endregion

// region nearest
fun nearestExample(): Pair<Int, Int> {
    val outer = MemoryLogger()
    val inner = MemoryLogger()
    context(outer) {
        save("바깥")
        context(inner) { save("안쪽") }
        save("다시 바깥")
    }
    return outer.lines.size to inner.lines.size
}
// endregion

// region migrated
context(logger: Logger)
fun startBusiness() {
    logger.add("영업 시작")
}

class Cashier(private val logger: Logger) {
    fun open() = context(logger) { startBusiness() }
}
// endregion
