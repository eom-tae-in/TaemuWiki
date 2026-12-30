// 노트: 14-04_연산자_오버로딩_규약
package core.delegation.errors

// region operator-rules
class Won(val amount: Int) {
    fun plus(other: Won): Won = Won(amount + other.amount)
}

class Bag {
    operator fun add(item: String) {} // ❌ 컴파일 오류(INAPPLICABLE_OPERATOR_MODIFIER)
    operator fun plus(item: String): Bag = Bag()
    operator fun plusAssign(item: String) {}
}

fun operatorRules() {
    Won(1) + Won(2) // ❌ 컴파일 오류(OPERATOR_MODIFIER_REQUIRED)
    Won(1) * 2 // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    var bag = Bag()
    bag += "사과" // ❌ 컴파일 오류(ASSIGN_OPERATOR_AMBIGUITY)
}
// endregion
