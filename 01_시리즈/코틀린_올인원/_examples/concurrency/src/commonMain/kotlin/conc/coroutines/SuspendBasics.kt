// 중단 함수 (노트 25-01_중단_함수(suspend))
package conc.coroutines

import kotlinx.coroutines.delay

// region first
suspend fun temperature(city: String): Int {
    delay(100)
    return city.length * 10
}

suspend fun report(cities: List<String>): String {
    val lines = mutableListOf<String>()
    for (city in cities) {
        val degrees = temperature(city)
        lines += "$city ${degrees}도"
    }
    return lines.joinToString()
}
// endregion

// region inline-lambda
suspend fun reportShort(cities: List<String>): String =
    cities.map { "$it ${temperature(it)}도" }.joinToString()
// endregion

// region suspend-type
suspend fun <T> withFallback(fallback: T, block: suspend () -> T): T =
    try {
        block()
    } catch (_: IllegalStateException) {
        fallback
    }
// endregion

// region interface
interface Storage {
    suspend fun load(key: String): String?
}

class MemoryStorage(private val items: Map<String, String>) : Storage {
    override suspend fun load(key: String): String? = items[key]
}
// endregion

// region busy
suspend fun busyWork(rounds: Int): Int {
    var sum = 0
    repeat(rounds) { sum += it % 3 }
    return sum
}
// endregion
