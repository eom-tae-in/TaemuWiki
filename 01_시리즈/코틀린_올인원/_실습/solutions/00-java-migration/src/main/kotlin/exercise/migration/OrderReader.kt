package exercise.migration

/** "라떼*2, 모카" 같은 글을 주문으로 읽는다. 끝에 남은 쉼표는 봐준다 */
object OrderReader {
    const val MAX_LINES = 5

    @JvmStatic
    @Throws(OrderFormatException::class)
    fun read(text: String, prices: Map<String, Int>): List<OrderLine> {
        if (text.isBlank()) throw OrderFormatException("주문이 비었어요")
        return text.split(",").dropLastWhile { it.isEmpty() }.map { readLine(it.trim(), prices) }
    }

    private fun readLine(cell: String, prices: Map<String, Int>): OrderLine {
        val menu = cell.substringBefore("*")
        val price = prices[menu] ?: throw OrderFormatException("없는 메뉴예요: $menu")
        val count = cell.substringAfter("*", missingDelimiterValue = "1")
        return OrderLine(menu, price, count.toIntOrNull() ?: throw OrderFormatException("개수가 이상해요: $count"))
    }
}
