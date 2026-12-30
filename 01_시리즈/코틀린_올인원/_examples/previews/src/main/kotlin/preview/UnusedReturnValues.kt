// 노트: 23-05_미사용_반환값_검사기
package preview.unused

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

// region cart
@MustUseReturnValues
class Cart(val items: List<String> = emptyList()) {
    fun add(item: String): Cart = Cart(items + item)

    @IgnorableReturnValue
    fun print(): Int {
        println(items)
        return items.size
    }
}
// endregion

// region use
fun filled(): Cart {
    val cart = Cart().add("귤").add("빵")
    cart.print()
    val _ = cart.add("맛만 보기")
    return cart
}
// endregion

// region contract
@OptIn(ExperimentalContracts::class)
inline fun <T, R> T.pass(block: (T) -> R): R {
    contract { returnsResultOf(block) }
    return block(this)
}
// endregion
