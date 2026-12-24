package com.example.stamps

import kotlin.test.Test
import kotlin.test.assertContains

class StampCardTest {
    @Test
    fun givesAFreeCupAtTheGoal() {
        val card = StampCard(goal = 2)
        assertContains(card.stamp(), "1번 남았어요")
        assertContains(card.stamp(), "한 잔 무료예요")
        assertContains(card.stamp(), "1번 남았어요")
    }
}
