package lab.calendar

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

// region internal-test
class HolidaysTest {
    @Test
    fun findsNext() = assertEquals(LocalDate(2027, 1, 1), nextHoliday(LocalDate(2026, 12, 24)))

    @Test
    fun seesInternal() = assertEquals(2, holidays.size)   // internal이지만 같은 모듈의 테스트라 보인다
}
// endregion
