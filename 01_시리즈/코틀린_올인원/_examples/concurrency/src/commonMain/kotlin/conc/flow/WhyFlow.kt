// 노트: 29-01_Flow가_필요한_이유
package conc.flow

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlin.time.Duration.Companion.milliseconds

// region shop
class PriceBook(private val log: MutableList<String>) {
    suspend fun ask(shop: String): String {
        log += "${shop}에 묻기"
        delay(100.milliseconds)
        return "$shop: 1000원"
    }
}
// endregion

// region all-at-once
suspend fun PriceBook.askAll(shops: List<String>): List<String> = shops.map { ask(it) }
// endregion

// region callback
suspend fun PriceBook.askEach(shops: List<String>, onPrice: (String) -> Unit) {
    for (shop in shops) onPrice(ask(shop))
}
// endregion

// region one-by-one
fun PriceBook.prices(shops: List<String>): Flow<String> = flow {
    for (shop in shops) emit(ask(shop))
}
// endregion

// region compare
val threeShops = listOf("가", "나", "다")

suspend fun showAll(log: MutableList<String>) {
    val prices = PriceBook(log).askAll(threeShops)
    for (price in prices) log += "화면 — $price"
}

suspend fun showEach(log: MutableList<String>) {
    PriceBook(log).prices(threeShops).collect { price -> log += "화면 — $price" }
}
// endregion

// region just-one
suspend fun onlyFirst(log: MutableList<String>): String = PriceBook(log).prices(threeShops).first()

suspend fun asList(log: MutableList<String>): List<String> = PriceBook(log).prices(threeShops).toList()
// endregion
