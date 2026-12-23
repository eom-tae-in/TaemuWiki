// 노트: 10-06_동등성과_equals·hashCode
package core.types

// region two-questions
class Coupon(val code: String)

fun twoQuestions(): List<Boolean> {
    val first = Coupon("WINTER")
    val sameObject = first
    val sameCode = Coupon("WINTER")
    return listOf(first == sameObject, first === sameObject, first == sameCode, first === sameCode)
}
// endregion

// region with-equals
class Point(val x: Int, val y: Int) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Point) return false
        return x == other.x && y == other.y
    }

    override fun hashCode(): Int = 31 * x + y

    override fun toString(): String = "($x, $y)"
}
// endregion

// region data-class
data class Seat(val row: Char, val number: Int)
// endregion

// region null-safe
fun nullSafe(a: String?, b: String?): Boolean = a == b
// endregion

// region broken-hash
class BrokenPoint(val x: Int, val y: Int) {
    private val identity = nextIdentity++

    override fun equals(other: Any?): Boolean = other is BrokenPoint && x == other.x && y == other.y

    override fun hashCode(): Int = identity   // equals가 같다고 해도 매번 다른 값

    companion object {
        private var nextIdentity = 0
    }
}
// endregion

// region mutable-key
class MutableTag(var name: String) {
    override fun equals(other: Any?): Boolean = other is MutableTag && name == other.name
    override fun hashCode(): Int = name.hashCode()
}

fun lostInTheSet(): List<Boolean> {
    val tag = MutableTag("초안")
    val tags = hashSetOf(tag)
    val before = tag in tags
    tag.name = "완료"
    return listOf(before, tag in tags, tags.first() === tag)
}
// endregion

// region arrays
fun arrays(): List<Boolean> {
    val a = intArrayOf(1, 2)
    val b = intArrayOf(1, 2)
    return listOf(a == b, a.contentEquals(b), a.toList() == b.toList())
}
// endregion

// region collections
fun collections(): List<Boolean> = listOf(
    listOf(1, 2) == mutableListOf(1, 2),
    listOf(1, 2) == listOf(2, 1),
    setOf(1, 2) == setOf(2, 1),
    (setOf(1, 2) as Any) == (listOf(1, 2) as Any),
)
// endregion

// region boxed
fun boxedIdentity(number: Int): Pair<Boolean, Boolean> {
    val first: Any = number
    val second: Any = number
    return (first == second) to (first === second)
}
// endregion
