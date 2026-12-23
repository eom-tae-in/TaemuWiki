// 07-03 예제 검증
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DesignChoicesTest {
    @Test
    fun explicitConversion() {
        assertEquals(3L, averageSeconds(totalMillis = 9_000, count = 3))
        val mixed = 1 + 1_000L                       // 산술 연산에서는 섞어 쓸 수 있고 결과는 Long
        assertEquals(1_001L, mixed)
    }

    @Test
    fun companionInsteadOfStatic() {
        assertEquals("코린이", Member.of("코린이")?.nickname)
        assertNull(Member.of(""))
        assertNull(Member.of("아주아주아주긴닉네임입니다"))
    }

    @Test
    fun failureAsExceptionOrValue() {
        val good = mapOf("port" to "8080")
        val bad = mapOf("port" to "팔천팔십")
        assertEquals(8080, requirePort(good))
        assertFailsWith<ConfigException> { requirePort(bad) }
        assertEquals(8080, portOrNull(good))
        assertNull(portOrNull(bad))
    }
}
