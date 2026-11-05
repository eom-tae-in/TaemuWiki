// 01-02 숫자 표현 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.computer

import kotlin.test.Test
import kotlin.test.assertEquals

class NumberBitsTest {
    @Test
    fun placeValues() {
        assertEquals(5, readUnsigned("101"))
        assertEquals(42, readUnsigned("00101010"))
        assertEquals(255, readUnsigned("11111111"))
        assertEquals("00101010", toBinary(42))
    }

    @Test
    fun twosComplementBitsOfNegativeNumbers() {
        assertEquals("11111111", toBinary(-1))
        assertEquals("10000000", toBinary(-128))
        assertEquals("11111110", toBinary(-2))
        assertEquals(-1, readSigned8("11111111"))
        assertEquals(-128, readSigned8("10000000"))
        assertEquals(127, readSigned8("01111111"))
        assertEquals(-5, negateByRule(5))
        assertEquals(5, negateByRule(-5))
        assertEquals("11111111111111111111111111111111", toBinary(-1, 32))
    }

    @Test
    fun byteCounterWrapsAround() {
        val values = countBytesFrom(125.toByte(), 5).map { it.toInt() }
        assertEquals(listOf(125, 126, 127, -128, -127), values)
        assertEquals(listOf("01111101", "01111110", "01111111", "10000000", "10000001"), values.map { toBinary(it) })
    }

    @Test
    fun overflowWrapsWithoutError() {
        assertEquals(listOf(-2147483648, -2147483648, -126), overflowExamples())
        assertEquals("10000010", toBinary(130))
        assertEquals(0, 256.toByte().toInt())
        assertEquals(Int.MIN_VALUE, kotlin.math.abs(Int.MIN_VALUE))   // 9절 오해 4
    }

    @Test
    fun floatingPointIsApproximate() {
        assertEquals(listOf(false, true, true), floatingPointExamples())
        assertEquals("3fb999999999999a", bitsOfPointOne())
    }

    @Test
    fun quizAnswers() {
        assertEquals("11111011", toBinary(-5))        // 1번
        assertEquals(-56, 200.toByte().toInt())       // 3번
        assertEquals(-127, (127.toByte() + 2).toByte().toInt()) // 2번: 127 + 2 → -127
    }
}
