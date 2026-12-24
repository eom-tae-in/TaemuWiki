package ops

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

// region menus
class Menus {
    var trips = 0
        private set

    suspend fun nameOf(id: Int): String = namesOf(listOf(id)).single()

    suspend fun namesOf(ids: List<Int>): List<String> {
        trips += 1
        delay(30.milliseconds)   // 다녀오는 데 걸리는 시간
        return ids.map { "메뉴$it" }
    }
}
// endregion

// region page
suspend fun oneByOne(ids: List<Int>, menus: Menus): List<String> =
    ids.map { menus.nameOf(it) }

suspend fun allAtOnce(ids: List<Int>, menus: Menus): List<String> =
    menus.namesOf(ids)
// endregion
