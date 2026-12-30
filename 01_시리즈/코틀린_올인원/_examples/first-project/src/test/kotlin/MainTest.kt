// region test
import kotlin.test.Test
import kotlin.test.assertEquals

class MainTest {
    @Test
    fun `이름을 넣어 인사한다`() {
        assertEquals("안녕, 민지!", greeting("민지"))
    }
}
// endregion
