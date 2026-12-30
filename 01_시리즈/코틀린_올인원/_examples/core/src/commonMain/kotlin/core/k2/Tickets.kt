// 노트: 47-02. K2가 K1보다 더 알아보는 코드.
package core.k2

// region or-check
interface Discounted { val rate: Int }

class Child(override val rate: Int = 50) : Discounted
class Senior(override val rate: Int = 30) : Discounted

fun rateOf(visitor: Any): Int =
    if (visitor is Child || visitor is Senior) visitor.rate else 0
// endregion
