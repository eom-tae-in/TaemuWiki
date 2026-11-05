// 언어 보장 검증: 모든 타깃(JVM·JS·Wasm·Native)에서 같은 결과여야 한다.
package core.nullsafety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SmartCastsTest {
    @Test
    fun nullCheckNarrowsType() {
        assertEquals(3, lengthOrZero("코틀린"))
        assertEquals(0, lengthOrZero(null))
    }

    @Test
    fun earlyReturnNarrowsRestOfFunction() {
        assertEquals("KOTLIN", shout("kotlin"))
        assertEquals("(없음)", shout(null))
    }

    @Test
    fun whenBranchesNarrowEachBranch() {
        assertEquals("값 없음", describe(null))
        assertEquals("글자 2개", describe("안녕"))
        assertEquals("정수, 두 배는 42", describe(21))
        assertEquals("그 밖의 값: true", describe(true))
    }

    @Test
    fun logicalAndNarrowsRightHandSide() {
        assertTrue(isLongWord("smartcast"))
        assertFalse(isLongWord("cast"))
        assertFalse(isLongWord(123456))
    }

    @Test
    fun booleanVariableKeepsTypeInformation() {
        assertEquals(5, lengthIfText("hello"))
        assertEquals(-1, lengthIfText(10))
    }

    @Test
    fun localCopyOfMutablePropertyWorks() {
        assertEquals("안녕하세요, KIM님", greeting(Profile("kim")))
        assertEquals("안녕하세요", greeting(Profile(null)))
    }

    @Test
    fun elvisReturnNarrowsAfterward() {
        assertEquals("안녕하세요, 하나님", greetingOrNull(Profile("하나")))
        assertNull(greetingOrNull(Profile(null)))
    }

    @Test
    fun standardContractsEnableSmartCasts() {
        assertEquals('코', firstCharOrBlank("코틀린"))
        assertEquals(' ', firstCharOrBlank(""))
        assertEquals(' ', firstCharOrBlank(null))
        assertEquals("하나", requireName("  하나 "))
    }

    @Test
    fun aliasOfCheckedValueIsNarrowedToo() {
        assertEquals(4, lengthViaAlias("abcd"))
        assertEquals(0, lengthViaAlias(42))
    }

    @Test
    fun quizAnswersBehaveAsExplained() {
        assertEquals(2, itemLength(Box("상자")))
        assertEquals(0, itemLength(Box(null)))
        assertEquals(2, readOnlyCapture())
    }

    @Test
    fun localVarStaysNarrowedAfterNonNullAssignment() {
        assertEquals(3, lengthAfterTrim("  abc  "))
        assertEquals(0, lengthAfterTrim(null))
    }
}
