// 콜백과 이벤트 루프 (노트 04-04_콜백·퓨처·이벤트_루프)
package conc.basics

// region loop
class EventLoop {
    private val tasks = ArrayDeque<() -> Unit>()

    fun post(task: () -> Unit) {
        tasks.addLast(task)
    }

    fun run() {
        while (tasks.isNotEmpty()) {
            val task = tasks.removeFirst()
            task()
        }
    }
}
// endregion

// region loop-order
fun loopOrder(): List<String> {
    val log = mutableListOf<String>()
    val loop = EventLoop()
    loop.post {
        log += "가 시작"
        loop.post { log += "가가 부탁한 일" }
        log += "가 끝"
    }
    loop.post { log += "나" }
    loop.run()
    return log
}
// endregion

// region pyramid
class Shop(private val loop: EventLoop) {
    fun findMember(name: String, onDone: (Int?) -> Unit) = loop.post { onDone(if (name == "다온") 7 else null) }

    fun findOrders(member: Int, onDone: (List<String>) -> Unit) = loop.post { onDone(listOf("빵 $member", "우유")) }

    fun findPrice(order: String, onDone: (Int) -> Unit) = loop.post { onDone(order.length * 1_000) }
}

fun firstOrderPrice(shop: Shop, name: String, onDone: (String) -> Unit) {
    shop.findMember(name) { member ->
        if (member == null) {
            onDone("모르는 손님")
        } else {
            shop.findOrders(member) { orders ->
                shop.findPrice(orders.first()) { price ->
                    onDone("${orders.first()}: ${price}원")
                }
            }
        }
    }
}
// endregion
