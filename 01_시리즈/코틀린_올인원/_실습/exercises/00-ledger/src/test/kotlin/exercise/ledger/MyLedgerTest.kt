package exercise.ledger

import kotlin.test.Test
import kotlin.test.assertEquals

// 내가 만든 함수를 확인하는 테스트를 여기에 다섯 개 이상 더해요. 아래는 모양을 보여 주는 예예요.
class MyLedgerTest {
    @Test
    fun spacesAroundCellsAreFine() {
        assertEquals(AddResult.Added, Ledger().add("2026-12-03|지출|  8,500|식비  "))
    }
}
