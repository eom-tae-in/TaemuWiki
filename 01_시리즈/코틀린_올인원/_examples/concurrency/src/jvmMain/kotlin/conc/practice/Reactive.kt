// 노트: 34-02_리액티브_라이브러리_연동
package conc.practice

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactor.ReactorContext
import kotlinx.coroutines.reactor.asFlux
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.reactor.mono
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import kotlin.time.Duration.Companion.milliseconds

// region feed
/** 예전부터 쓰던 리액티브 코드예요 */
class PriceFeed {
    fun today(menu: String): Mono<Int> = if (menu == "라떼") Mono.just(4_500) else Mono.empty()
    fun changes(): Flux<Int> = Flux.just(4_500, 4_700, 5_000)
}
// endregion

// region to-coroutine
suspend fun priceTag(feed: PriceFeed, menu: String): String {
    val price = feed.today(menu).awaitSingleOrNull() ?: return "$menu 없음"
    return "$menu ${price}원"
}

fun priceBoard(feed: PriceFeed): Flow<String> = feed.changes().asFlow().map { "라떼 ${it}원" }
// endregion

// region to-reactive
class Kitchen {
    suspend fun cook(menu: String): String { delay(10.milliseconds); return "$menu 완성" }
    fun steps(): Flow<String> = flow { emit("굽기"); emit("담기") }
}

fun Kitchen.cookMono(menu: String): Mono<String> = mono { cook(menu) }
fun Kitchen.stepsFlux(): Flux<String> = steps().asFlux()
// endregion

// region demand
fun orders(log: MutableList<String>): Flux<Int> = Flux.range(1, 200)
    .doOnRequest { log += "${it}개 주세요" }
    .doOnCancel { log += "그만 주세요" }

suspend fun takeAll(log: MutableList<String>) = orders(log).asFlow().collect { }
suspend fun takeByTen(log: MutableList<String>) = orders(log).asFlow().buffer(10).take(15).collect { }
// endregion

// region context
suspend fun whoAsked(): String =
    currentCoroutineContext()[ReactorContext]?.context?.getOrDefault("손님", "누군가") ?: "누군가"

fun greet(): Mono<String> = mono { "${whoAsked()}님, 어서 오세요" }
// endregion
