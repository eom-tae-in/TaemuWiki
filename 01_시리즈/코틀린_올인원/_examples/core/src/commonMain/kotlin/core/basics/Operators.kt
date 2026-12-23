// 노트: 09-05_기본_연산자
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.basics

// region division
fun split(total: Int, people: Int): Pair<Int, Int> = Pair(total / people, total % people)

fun weekdayAfter(today: Int, days: Int): Int = (today + days).mod(7)

fun weekdayWithRem(today: Int, days: Int): Int = (today + days) % 7
// endregion

// region increment
fun prefixAndPostfix(): List<Int> {
    var count = 5
    val before = count++
    val after = ++count
    return listOf(before, after, count)
}
// endregion

// region short-circuit
class Checks {
    val called = mutableListOf<String>()

    fun check(name: String, result: Boolean): Boolean {
        called += name
        return result
    }
}

fun calledWithAnd(first: Boolean): List<String> {
    val checks = Checks()
    checks.check("로그인", first) && checks.check("권한", true)
    return checks.called
}

fun calledWithAndFunction(first: Boolean): List<String> {
    val checks = Checks()
    checks.check("로그인", first) and checks.check("권한", true)
    return checks.called
}
// endregion

// region bits
const val READ = 0b001
const val WRITE = 0b010
const val DELETE = 0b100

fun canWrite(permissions: Int): Boolean = permissions and WRITE != 0

fun grant(permissions: Int, extra: Int): Int = permissions or extra

fun revoke(permissions: Int, removed: Int): Int = permissions and removed.inv()
// endregion

// region precedence
fun precedence(): List<Int> = listOf(
    2 + 3 * 4,
    (2 + 3) * 4,
    1 shl 2 + 1,
    (1 shl 2) + 1,
    -7 / 2,
)

fun rangeEnd(size: Int): IntRange = 0..size - 1
// endregion

// region equality
class Ticket(val seat: String)

fun equalityOfLists(): List<Boolean> {
    val first = mutableListOf("A1")
    val second = mutableListOf("A1")
    val same = first
    return listOf(first == second, first === second, first === same)
}

fun equalityOfPlainClass(): List<Boolean> {
    val first = Ticket("A1")
    val second = Ticket("A1")
    return listOf(first == second, first === second)
}
// endregion

// region elvis-precedence
fun nextCountWrong(count: Int?): Int = count ?: 0 + 1

fun nextCount(count: Int?): Int = (count ?: 0) + 1
// endregion
