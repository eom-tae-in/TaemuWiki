package lab.planner

import kotlin.test.Test
import kotlin.test.assertEquals

class CountdownTest {
    @Test
    fun counts() = assertEquals("쉬는 날까지 8일", countdown("2026-12-24"))
}
