package exercise.cafe

import kotlin.test.Test
import kotlin.test.assertEquals

// 내 테스트를 세 개 이상 더해요. 아래는 모양을 보여 주는 예예요.
class MyCafeTest {
    @Test
    fun oneCupIsTheDefault() {
        assertEquals(1, NewOrder("라테").cups)
    }
}
