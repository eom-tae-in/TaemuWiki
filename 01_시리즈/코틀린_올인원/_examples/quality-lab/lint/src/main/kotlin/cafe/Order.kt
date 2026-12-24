package cafe

import java.io.File

// region order
data class Order(val menu: String, val count: Int)

fun priceOf(order: Order): Int = order.count * 4500

fun parse(text: String): Order? =
    try {
        val (menu, count) = text.split(",")
        Order(menu, count.toInt())
    } catch (error: Exception) {
        null
    }

fun firstOrder(file: File): Order? {
    val reader = file.bufferedReader()
    return parse(reader.readLine())
}

fun label(order: Order): String = order.menu?.trim() ?: "이름 없음"
// endregion
