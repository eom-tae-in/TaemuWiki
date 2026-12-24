// 노트: 99-06_연산자_규약_치트시트
package core.delegation

import kotlin.test.Test
import kotlin.test.assertEquals

class OperatorCallsTest {
    private fun assertCalls(vararg expected: String, expression: (Spy, Spy) -> Any?) =
        assertEquals(expected.toList(), callsOf(expression))

    // region arithmetic
    @Test
    fun arithmetic() {
        assertCalls("a.plus(1)") { a, _ -> a + 1 }
        assertCalls("b.times(2)", "a.plus(b)") { a, b -> a + b * 2 }
        assertCalls("a.unaryMinus()", "a.rem(3)") { a, _ -> -a % 3 }
        assertCalls("a.not()") { a, _ -> !a }
    }
    // endregion

    // region assignment
    @Test
    fun assignmentsWithoutPlusAssign() {
        assertCalls("a.plus(1)") { a, _ -> var total = a; total += 1 }
        assertCalls("a.inc()") { a, _ -> var floor = a; floor++ }
        assertCalls("a.get(0)", "a.set(0, 5)") { a, _ -> a[0] += 5 }
    }
    // endregion

    // region places
    @Test
    fun placesAndCalls() {
        assertCalls("a.get(1, 2)") { a, _ -> a[1, 2] }
        assertCalls("a.set(1, 9)") { a, _ -> a[1] = 9 }
        assertCalls("b.contains(1)") { _, b -> 1 in b }
        assertCalls("b.contains(1)") { _, b -> 1 !in b }
        assertCalls("a.rangeTo(9)") { a, _ -> a..9 }
        assertCalls("a.rangeUntil(9)") { a, _ -> a..<9 }
        assertCalls("a.invoke(1, 2)") { a, _ -> a(1, 2) }
    }
    // endregion

    // region comparison
    @Test
    fun comparison() {
        assertCalls("a.compareTo(b)") { a, b -> a >= b }
        assertCalls("a.equals(b)") { a, b -> a == b }
        assertCalls("a.equals(b)") { a, b -> a != b }
        assertCalls() { a, _ -> a == null }
        assertCalls() { a, b -> a === b }
    }
    // endregion

    // region declarations
    @Test
    fun loopsAndDeclarations() {
        assertCalls("a.iterator()") { a, _ -> for (item in a) check(item == 7) }
        assertCalls("a.component1()", "a.component2()") { a, _ ->
            val [x, y] = a
            check(x < y)
        }
        assertCalls("a.component2()") { a, _ -> val [_, y] = a; check(y == 2) }
        assertCalls("a.setValue(count, 3)", "a.getValue(count)") { a, _ ->
            var count by a
            count = 3
            check(count == 0)
        }
    }
    // endregion
}
