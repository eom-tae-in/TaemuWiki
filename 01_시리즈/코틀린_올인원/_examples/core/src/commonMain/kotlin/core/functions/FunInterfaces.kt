// 노트: 12-09_fun_interface와_SAM_변환
package core.functions

// region fun-interface
fun interface PriceRule {
    fun apply(price: Int): Int

    fun preview(price: Int): String = "$price → ${apply(price)}"      // 본문이 있는 함수는 더 있어도 된다
}

val halfPrice = PriceRule { it / 2 }                                  // SAM 변환
// endregion

// region three-ways
fun charge(price: Int, rule: PriceRule): Int = rule.apply(price)

fun addThousand(price: Int): Int = price + 1_000

fun threeWays(): List<Int> = listOf(
    charge(10_000, object : PriceRule {
        override fun apply(price: Int): Int = price - 500
    }),
    charge(10_000) { it - 500 },                                      // 인자 자리에서 저절로 변환
    charge(10_000, ::addThousand),                                    // 함수 참조도 된다
)
// endregion

// region distinct-types
fun interface IsValidName { fun check(text: String): Boolean }
fun interface IsValidEmail { fun check(text: String): Boolean }

fun canJoin(name: String, email: String, nameRule: IsValidName, emailRule: IsValidEmail): Boolean =
    nameRule.check(name) && emailRule.check(email)
// endregion

// region listener-identity
fun interface Listener {
    fun onEvent(name: String)
}

class EventSource {
    private val listeners = mutableListOf<Listener>()
    fun add(listener: Listener) { listeners += listener }
    fun remove(listener: Listener): Boolean = listeners.remove(listener)
}

fun removeByLambda(): List<Boolean> {
    val source = EventSource()
    var count = 0
    source.add { count += 1 }
    val sameCode = source.remove { count += 1 }                       // 같은 글자, 다른 객체

    val kept = Listener { count += 1 }                                // 이름을 붙여 갖고 있으면
    source.add(kept)
    return listOf(sameCode, source.remove(kept))                      // 뺄 수 있다
}
// endregion
