package kiosk

import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TurnsTest {
    @Test
    fun timersOutliveTheCaller(): Promise<Unit> = Promise { done, _ ->
        val order = mutableListOf<String>()
        openShop { order += it }
        order += "부른 쪽이 끝났어요"
        setTimeout({ assertEquals(listOf("문을 열었어요", "부른 쪽이 끝났어요", "첫 손님이 왔어요"), order); done(Unit) }, 100)
    }

    // region sold
    @Test
    fun nothingCutsInBetweenTwoLines(): Promise<Unit> = Promise { done, _ ->
        var sold = 0
        repeat(1_000) {
            setTimeout({
                val before = sold
                sold = before + 1
            }, 0)
        }
        setTimeout({ assertEquals(1_000, sold); done(Unit) }, 50)
    }
    // endregion

    @Test
    fun longWorkDelaysTheTimer(): Promise<Unit> =
        Promise { done, _ -> lateness({ busyFor(100) }) { done(it) } }
            .then { late: dynamic -> assertTrue(late >= 100.0) }

    @Test
    fun slicesLetTheTimerIn(): Promise<Unit> =
        Promise { done, _ -> lateness({ inSlices(10, { busyFor(10) }) {} }) { done(it) } }
            .then { late: dynamic -> assertTrue(late < 60.0) }

    @Test
    fun propertiesWaitForTheirFile() {
        prepared.clear()
        Sign("어서 오세요")
        assertEquals(emptyList(), prepared.toList())
        greeting()
        assertEquals(listOf("메뉴판을 만들었다"), prepared.toList())
    }
}
