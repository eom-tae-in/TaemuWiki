// 노트: 13-11_value_class
package core.classes

import kotlin.jvm.JvmInline

// region wrapper
@JvmInline
value class UserId(val value: Int)

@JvmInline
value class OrderId(val value: Int)

fun cancel(user: UserId, order: OrderId): String = "${user.value}번 회원의 ${order.value}번 주문"
// endregion

// region validated
@JvmInline
value class Percent(val value: Int) {
    init {
        require(value in 0..100) { "0에서 100 사이여야 해요: $value" }
    }

    operator fun plus(other: Percent): Percent = Percent(minOf(100, value + other.value))
    fun of(amount: Int): Int = amount * value / 100
    override fun toString(): String = "$value%"
}
// endregion

// region equality
fun valueEquality(): List<Boolean> = listOf(
    UserId(7) == UserId(7),
    setOf(UserId(7), UserId(7)).size == 1,
    UserId(7).equals(OrderId(7)),
)
// endregion

// region boxing-places
fun <T> generic(value: T): T = value
fun nullable(value: UserId?): Int = value?.value ?: -1

fun boxingPlaces(): List<Int> {
    val id = UserId(7)
    val ids: List<UserId> = listOf(id)                      // 제네릭 자리
    return listOf(generic(id).value, nullable(id), ids[0].value)
}
// endregion
