package bus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class OpenBoardJsTest {
    @Test
    fun step5_noServerIsNotACrash() = runTest {
        val board = openBoard("강남역", "http://localhost:1")
        board.refresh()
        assertEquals(BoardState.Empty("연결을 확인해 주세요"), board.state.value)
    }
}
