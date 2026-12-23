// 노트: 10-99_타입_시스템_복습
package core.types

// region quiz-inference
fun quizInference(flag: Boolean): String {
    val a = if (flag) 1 else null
    val b = a ?: return "a가 없어요"
    val c = listOf(b, 2)
    return "${c.sum()}"
}
// endregion

// region quiz-equality
class Tag(val name: String)
data class Label(val name: String)

fun quizEquality(): List<Boolean> = listOf(
    Tag("a") == Tag("a"),
    Label("a") == Label("a"),
    Label("a") === Label("a"),
    listOf(Tag("a")) == listOf(Tag("a")),
    listOf(Label("a")) == listOf(Label("a")),
)
// endregion

// region quiz-cast
fun quizCast(value: Any): String {
    val number = value as? Int ?: return "정수가 아니에요"
    return "두 배는 ${number * 2}"
}
// endregion

// region order-line
typealias RawRow = Map<String, Any?>

data class OrderLine(val menu: String, val count: Int, val price: Long) {
    val amount: Long get() = price * count
}

fun badRow(reason: String): Nothing = throw IllegalArgumentException("잘못된 줄: $reason")

fun toOrderLine(row: RawRow): OrderLine {
    val menu = row["menu"] as? String ?: badRow("menu")
    val count = row["count"] as? Int ?: badRow("count")
    val price = when (val raw = row["price"]) {
        is Int -> raw.toLong()
        is Long -> raw
        else -> badRow("price")
    }
    return OrderLine(menu, count, price)
}
// endregion
