// 01-03 문자와 인코딩 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.computer

import kotlin.test.Test
import kotlin.test.assertEquals

class TextEncodingTest {
    @Test
    fun threeKindsOfLength() {
        assertEquals(listOf(1, 1, 1), lengths("A"))
        assertEquals(listOf(1, 1, 3), lengths("가"))
        assertEquals(listOf(2, 1, 4), lengths("😀"))
        assertEquals(listOf(4, 3, 8), lengths("A가😀"))
    }

    @Test
    fun codePointsAndCodeUnits() {
        assertEquals(listOf("U+0041", "U+AC00", "U+1F600"), codePoints("A가😀").map(::unicodeName))
        val emoji = "😀"
        assertEquals(listOf(0xD83D, 0xDE00), emoji.map { it.code })   // 서로게이트 쌍
        assertEquals(44032, '가'.code)
    }

    @Test
    fun utf8Bytes() {
        assertEquals(listOf("41"), utf8Hex("A"))
        assertEquals(listOf("EA", "B0", "80"), utf8Hex("가"))
        assertEquals(listOf("F0", "9F", "98", "80"), utf8Hex("😀"))
        assertEquals("가", byteArrayOf(0xEA.toByte(), 0xB0.toByte(), 0x80.toByte()).decodeToString())
    }

    @Test
    fun mojibakeAndCutBytes() {
        assertEquals("ê°\u0080", mojibakeOfGa())
        assertEquals("가�", cutInTheMiddle())
    }

    @Test
    fun composedAndDecomposedHangul() {
        assertEquals(listOf(false, 1, 2), looksTheSame())
        assertEquals(listOf(0x1100, 0x1161), codePoints(decomposedGa))
    }

    @Test
    fun quizAnswers() {
        assertEquals(listOf(5, 5, 15), lengths("코틀린입문"))      // 1번
        assertEquals(listOf(2, 1, 4), lengths("🥦"))              // 2번
        assertEquals(listOf("C3", "A9"), utf8Hex("é"))           // 3번: U+00E9는 2바이트
    }
}
