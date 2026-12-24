// 노트: 06-01_HTTP_기초
package web

// region messages
data class Request(val method: String, val path: String, val body: String = "")

data class Reply(val status: Int, val body: String = "", val headers: Map<String, String> = emptyMap())
// endregion

class Cafe {
    private val menu = mapOf("latte" to 5_000, "tea" to 4_000)
    private val orders = mutableMapOf<Int, String>()
    private var lastNumber = 0

    // region answer
    fun answer(request: Request): Reply {
        val parts = request.path.trim('/').split('/')
        return when (request.method to parts.first()) {
            "GET" to "menu" -> price(parts.last())
            "POST" to "orders" -> order(request.body)
            "DELETE" to "orders" -> cancel(parts.last().toInt())
            else -> Reply(404, "그런 창구는 없어요")
        }
    }

    private fun price(name: String): Reply =
        menu[name]?.let { Reply(200, "${it}원") } ?: Reply(404, "그런 메뉴는 없어요")
    // endregion

    // region order
    private fun order(name: String): Reply {
        if (name !in menu) return Reply(400, "메뉴에 있는 이름을 적어 주세요")
        orders[++lastNumber] = name
        return Reply(201, headers = mapOf("Location" to "/orders/$lastNumber"))
    }

    private fun cancel(number: Int): Reply =
        if (orders.remove(number) != null) Reply(204) else Reply(404, "이미 없는 주문이에요")
    // endregion
}
