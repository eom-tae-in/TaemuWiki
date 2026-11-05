// 01-04 아주 작은 언어의 인터프리터·컴파일러·가상 머신 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.computer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MiniLanguageTest {
    @Test
    fun parseBuildsTreeWithPrecedence() {
        assertEquals(Plus(Num(1), Times(Num(2), Num(3))), parse("1 + 2 * 3"))
    }

    @Test
    fun interpreterAndCompiledCodeAgree() {
        assertEquals(7 to 7, pipeline("1 + 2 * 3"))
        assertEquals(20 to 20, pipeline("2 * 3 + 4 * 2 + 6"))
    }

    @Test
    fun compilerOnlyTranslates() {
        assertEquals(listOf("PUSH 1", "PUSH 2", "PUSH 3", "MUL", "ADD"), compile(parse("1 + 2 * 3")))
    }

    @Test
    fun vmStackTrace() {
        val trace = mutableListOf<String>()
        assertEquals(7, runBytecode(compile(parse("1 + 2 * 3")), trace))
        assertEquals(
            listOf("PUSH 1 → [1]", "PUSH 2 → [1, 2]", "PUSH 3 → [1, 2, 3]", "MUL → [1, 6]", "ADD → [7]"),
            trace,
        )
    }

    @Test
    fun errorsAreFoundBeforeRunning() {
        val e1 = assertFailsWith<IllegalStateException> { parse("1 +") }
        assertEquals("식이 끝났는데 숫자가 더 필요해요", e1.message)
        val e2 = assertFailsWith<IllegalStateException> { parse("1 + x") }
        assertEquals("숫자가 와야 할 자리에 'x'이 있어요", e2.message)
    }

    @Test
    fun realKotlinFunction() {
        assertEquals(16, scoreOf(10, 2))
    }

    @Test
    fun quizAnswers() {
        assertEquals(listOf("PUSH 2", "PUSH 3", "MUL", "PUSH 4", "ADD"), compile(parse("2 * 3 + 4")))   // 1번
        assertEquals(10, interpret(parse("2 * 3 + 4")))
    }
}
