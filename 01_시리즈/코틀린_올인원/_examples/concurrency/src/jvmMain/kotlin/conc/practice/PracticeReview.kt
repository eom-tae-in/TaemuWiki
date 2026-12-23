// 노트: 34-99_코루틴_실전_복습
package conc.practice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.future.future
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.withContext
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.concurrent.CompletableFuture

// region legacy
/** 옛 재고 라이브러리. 답이 올 때까지 막아요 */
fun interface StockApi { fun count(menu: String): Int }

/** 리액티브로 쓴 가격 서비스 */
interface PriceApi {
    fun today(menu: String): Mono<Int>
    fun changes(menu: String): Flux<Int>
}
// endregion

// region shop
data class MenuCard(val menu: String, val price: Int?, val left: Int?)

class ShopFront(
    private val stock: StockApi,
    private val prices: PriceApi,
    private val worker: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4),
) {
    suspend fun card(menu: String): MenuCard = coroutineScope {
        val price = async { prices.today(menu).awaitSingleOrNull() }
        val left = async { leftOrNull(menu) }
        MenuCard(menu, price.await(), left.await())
    }

    fun priceChanges(menu: String): Flow<Int> = prices.changes(menu).asFlow().distinctUntilChanged()

    private suspend fun leftOrNull(menu: String): Int? = try {
        withContext(worker) { stock.count(menu) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IllegalStateException) {
        null   // 재고를 몰라도 메뉴는 보여 줘요
    }
}
// endregion

// region for-java
class ShopFrontForJava(private val shop: ShopFront, private val scope: CoroutineScope) {
    fun cardAsync(menu: String): CompletableFuture<MenuCard> = scope.future { shop.card(menu) }
}
// endregion
