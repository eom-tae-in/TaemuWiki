package conc.why

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TwoOnOneThreadTest {
    @Test
    fun coroutinesTakeTurns() = runTest {
        assertEquals(listOf("라면: 물 올리기", "김밥: 밥 펴기", "김밥: 말기", "라면: 면 넣기"), cookTogether())
    }
}
