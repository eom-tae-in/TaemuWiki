// 03-05 프로그래밍 패러다임 개요 — 같은 문제(장바구니 합계)를 세 가지 스타일로 푼다
package core.foundations.programming

// region item
data class Item(val name: String, val price: Int, val quantity: Int)

val sampleItems = listOf(
    Item("사과", 1_000, 3),
    Item("배", 3_000, 1),
    Item("포도", 5_000, 0),     // 수량이 0인 상품은 합계에서 뺀다
)
// endregion

// region procedural
/** 절차적: 할 일을 순서대로 적고, 변수(상태)를 바꿔 가며 결과를 만든다. */
fun totalProcedural(items: List<Item>): Int {
    var total = 0
    for (item in items) {
        if (item.quantity > 0) {
            total += item.price * item.quantity
        }
    }
    return total
}
// endregion

// region object-oriented
/** 객체지향: 데이터(담긴 상품)와 그것을 다루는 동작(담기, 합계)을 한 객체에 묶고, 상태는 안에 감춘다. */
class Cart {
    private val items = mutableListOf<Item>()   // 바깥에서 직접 바꿀 수 없는 상태

    fun add(item: Item) {
        if (item.quantity > 0) items += item     // 규칙(수량 0은 담지 않음)을 객체가 지킨다
    }

    fun total(): Int = items.sumOf { it.price * it.quantity }

    val size: Int get() = items.size
}

fun totalObjectOriented(items: List<Item>): Int {
    val cart = Cart()
    for (item in items) cart.add(item)
    return cart.total()
}
// endregion

// region functional
/** 함수형: 바꾸지 않는 데이터에 "결과만 돌려주는" 함수를 이어 붙여 답을 만든다. */
fun totalFunctional(items: List<Item>): Int =
    items.filter { it.quantity > 0 }
        .sumOf { it.price * it.quantity }
// endregion

// region immutability
/** 불변 데이터는 고치지 않고, 바뀐 사본을 만든다. 원래 값은 그대로 남는다. */
fun discounted(items: List<Item>, percent: Int): List<Item> =
    items.map { it.copy(price = it.price * (100 - percent) / 100) }
// endregion

// region shared-state
/** 바꿀 수 있는 상태를 여러 곳이 함께 쓰면, 같은 호출이 언제 하느냐에 따라 다른 결과를 낸다. */
class Discounter(var percent: Int) {
    fun apply(price: Int): Int = price * (100 - percent) / 100
}

fun sharedStateSurprise(): List<Int> {
    val discounter = Discounter(10)
    val before = discounter.apply(10_000)   // 9000
    discounter.percent = 50                 // 다른 기능이 같은 객체를 바꿨다
    val after = discounter.apply(10_000)    // 5000: 같은 호출인데 결과가 다르다
    return listOf(before, after)
}
// endregion
