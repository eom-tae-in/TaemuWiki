// 중단 함수 조합 (노트 25-05_중단_함수_조합)
package conc.coroutines

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

// region parts
suspend fun weather(city: String): String {
    delay(100)
    return "$city 맑음"
}

suspend fun dust(city: String): String {
    delay(200)
    return "먼지 적음"
}

suspend fun nearestCity(): String {
    delay(50)
    return "서울"
}
// endregion

// region sequential
suspend fun widgetInOrder(): String {
    val city = nearestCity()
    val sky = weather(city)
    val air = dust(city)
    return "$sky, $air"
}
// endregion

// region concurrent
suspend fun widgetTogether(): String = coroutineScope {
    val city = nearestCity()
    val sky = async { weather(city) }
    val air = async { dust(city) }
    "${sky.await()}, ${air.await()}"
}
// endregion

// region await-too-early
suspend fun widgetByMistake(): String = coroutineScope {
    val city = nearestCity()
    val sky = async { weather(city) }.await()
    val air = async { dust(city) }.await()
    "$sky, $air"
}
// endregion

// region many-cities
suspend fun allCities(cities: List<String>): List<String> = coroutineScope {
    cities.map { city -> async { weather(city) } }.awaitAll()
}
// endregion

// region lazy
suspend fun lazyWithoutStart(): String = coroutineScope {
    val sky = async(start = CoroutineStart.LAZY) { weather("서울") }
    val air = async(start = CoroutineStart.LAZY) { dust("서울") }
    "${sky.await()}, ${air.await()}"
}

suspend fun onlyIfNeeded(outdoors: Boolean): String = coroutineScope {
    val air = async(start = CoroutineStart.LAZY) { dust("서울") }
    if (outdoors) {
        air.await()
    } else {
        air.cancel()
        "집에 있을래요"
    }
}
// endregion
