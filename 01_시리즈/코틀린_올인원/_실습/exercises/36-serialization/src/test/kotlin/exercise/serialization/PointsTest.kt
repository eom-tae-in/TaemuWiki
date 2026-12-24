package exercise.serialization

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PointsTest {
    @Test
    fun `문제 1 - 회사의 이름으로 적는다`() {
        assertEquals("""{"owner_name":"하나","points":300}""", writeCard(PointCard("하나", 300, Level.BASIC)))
        assertEquals("""{"owner_name":"하나","points":300,"level":"GOLD"}""", writeCard(PointCard("하나", 300, Level.GOLD)))
    }

    @Test
    fun `문제 2 - 작년 글과 새 글을 모두 읽는다`() {
        assertEquals(PointCard("하나", 300, Level.GOLD), readCard("""{"owner_name":"하나","points":300,"level":"GOLD"}"""))
        assertEquals(PointCard("하나", 20, Level.BASIC), readCard("""{"nick":"하나","points":20}"""))
        assertEquals(PointCard("하나", 20, Level.BASIC), readCard("""{"owner_name":"하나","points":20,"level":"DIAMOND","color":"red"}"""))
    }

    @Test
    fun `문제 3 - 갈래의 이름표를 붙인다`() {
        assertEquals("""[{"kind":"earn","points":100}]""", writeHistory(listOf(Earned(100))))
        assertEquals(
            """[{"kind":"earn","points":100},{"kind":"spend","points":30,"at":"모퉁이 카페"}]""",
            writeHistory(listOf(Earned(100), Spent(30, "모퉁이 카페"))),
        )
    }

    @Test
    fun `문제 4 - 남은 포인트를 셈한다`() {
        assertEquals(70, balanceOf("""[{"kind":"earn","points":100},{"points":30,"at":"카페","kind":"spend"}]"""))
        assertEquals(100, balanceOf("""[{"kind":"gift","from":"두리"},{"kind":"earn","points":100}]"""))
        assertEquals(0, balanceOf("[]"))
    }

    @Test
    fun `문제 5 - 원으로 적고 읽는다`() {
        assertEquals("\"5,000원\"", Json.encodeToString(WonAsText, Won(5000)))
        assertEquals("\"0원\"", Json.encodeToString(WonAsText, Won(0)))
        assertEquals("\"1,234,567원\"", Json.encodeToString(WonAsText, Won(1_234_567)))
        assertEquals(Won(5000), Json.decodeFromString(WonAsText, "\"5,000원\""))
        assertEquals(Won(5000), Json.decodeFromString(WonAsText, "\"5000원\""))
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString(WonAsText, "\"5000\"") }
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString(WonAsText, "\"오천원\"") }
    }

    @Test
    fun `문제 6 - 믿을 수 없는 글을 거른다`() {
        assertEquals(PointCard("하나", 0, Level.BASIC), cardFromCustomer("""{"owner_name":"하나","points":0}"""))
        assertNull(cardFromCustomer("포인트 주세요"))
        assertNull(cardFromCustomer("""{"points":10}"""))
        assertNull(cardFromCustomer("""{"owner_name":" ","points":10}"""))
        assertNull(cardFromCustomer("""{"owner_name":"하나","points":-1}"""))
    }
}
