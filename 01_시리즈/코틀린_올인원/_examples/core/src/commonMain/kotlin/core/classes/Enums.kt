// 노트: 13-07_enum_class
package core.classes

// region declaration
enum class OrderStatus(val label: String) {
    RECEIVED("접수"),
    COOKING("조리 중"),
    DELIVERED("배달 완료");                                   // 뒤에 함수가 있으면 세미콜론

    val isFinished: Boolean get() = this == DELIVERED
}
// endregion

// region exhaustive-when
fun nextStep(status: OrderStatus): String = when (status) {
    OrderStatus.RECEIVED -> "주방에 알리기"
    OrderStatus.COOKING -> "배달원 부르기"
    OrderStatus.DELIVERED -> "후기 부탁하기"
}
// endregion

// region entries
fun entriesAndLookup(): List<Any?> = listOf(
    OrderStatus.entries.map { it.label },
    OrderStatus.COOKING.name,
    OrderStatus.COOKING.ordinal,
    OrderStatus.valueOf("COOKING").label,
    OrderStatus.entries.find { it.name == "LOST" },          // 없으면 null
    OrderStatus.RECEIVED < OrderStatus.DELIVERED,            // 선언한 순서로 비교
)
// endregion

// region per-constant
enum class Discount {
    NONE { override fun apply(price: Int) = price },
    HALF { override fun apply(price: Int) = price / 2 },
    THOUSAND_OFF { override fun apply(price: Int) = maxOf(0, price - 1_000) };

    abstract fun apply(price: Int): Int
}
// endregion

// region stable-code
enum class Grade(val code: String) {
    BASIC("B"), GOLD("G"), VIP("V");

    companion object {
        fun fromCode(code: String): Grade? = entries.find { it.code == code }   // 저장은 순서가 아니라 code로
    }
}
// endregion
