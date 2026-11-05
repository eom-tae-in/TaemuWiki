package exercise.closures

import kotlin.test.Test
import kotlin.test.assertEquals

class ClosuresTest {
    @Test
    fun accumulatorKeepsRunningTotal() {
        val acc = makeAccumulator(10)
        assertEquals(15, acc(5))
        assertEquals(18, acc(3))
        val other = makeAccumulator(0)
        assertEquals(1, other(1))     // 다른 누적기는 자기만의 합을 가진다
        assertEquals(20, acc(2))
    }

    @Test
    fun idGeneratorsCountSeparately() {
        val users = makeIdGenerator("user")
        val orders = makeIdGenerator("order")
        assertEquals("user-1", users())
        assertEquals("user-2", users())
        assertEquals("order-1", orders())
        assertEquals("user-3", users())
    }

    @Test
    fun memoizeCallsFunctionOncePerArgument() {
        var calls = 0
        val square = memoize { x: Int -> calls++; x * x }
        assertEquals(9, square(3))
        assertEquals(9, square(3))
        assertEquals(16, square(4))
        assertEquals(2, calls)
    }

    @Test
    fun memoizeAlsoRemembersNullResults() {
        var calls = 0
        val findUser = memoize { id: Int -> calls++; if (id == 1) "관리자" else null }
        assertEquals(null, findUser(7))
        assertEquals(null, findUser(7))
        assertEquals("관리자", findUser(1))
        assertEquals(2, calls, "결과가 null인 인자도 f를 한 번만 실행한다")
    }

    @Test
    fun buttonsRememberTheirOwnPosition() {
        val buttons = makeButtons(listOf("확인", "취소", "도움말"))
        assertEquals(listOf("확인 (1번째)", "취소 (2번째)", "도움말 (3번째)"), buttons.map { it() })
    }
}
