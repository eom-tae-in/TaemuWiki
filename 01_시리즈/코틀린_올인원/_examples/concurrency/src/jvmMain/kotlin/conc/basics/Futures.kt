// 퓨처로 이어 쓰기 (노트 04-04_콜백·퓨처·이벤트_루프)
package conc.basics

import java.util.concurrent.CompletableFuture

// region future
class FutureShop {
    fun findMember(name: String): CompletableFuture<Int> = CompletableFuture.supplyAsync {
        if (name == "다온") 7 else error("모르는 손님")
    }

    fun findOrders(member: Int): CompletableFuture<List<String>> =
        CompletableFuture.supplyAsync { listOf("빵 $member", "우유") }

    fun findPrice(order: String): CompletableFuture<Int> = CompletableFuture.supplyAsync { order.length * 1_000 }
}

fun firstOrderPrice(shop: FutureShop, name: String): CompletableFuture<String> = shop.findMember(name)
    .thenCompose { member -> shop.findOrders(member) }
    .thenCompose { orders -> shop.findPrice(orders.first()).thenApply { "${orders.first()}: ${it}원" } }
    .exceptionally { failure -> failure.cause?.message ?: "알 수 없는 문제" }
// endregion
