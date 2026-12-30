// 노트: 11-03_안전한_호출과_엘비스_연산자
package core.nullsafety

// region chain
fun cityOf(order: Order?): String? = order?.customer?.address?.city

fun cityLabel(order: Order?): String = cityOf(order) ?: "주소 미등록"
// endregion

// region elvis-exit
fun shippingLabel(order: Order): String {
    val customer = order.customer ?: return "비회원 주문"
    val city = customer.address?.city
        ?: throw IllegalStateException("${customer.name}님의 주소가 없어요")
    return "$city, ${customer.name}"
}
// endregion

// region evaluation-order
fun evaluationOrder(cached: String?): List<String> {
    val log = mutableListOf<String>()
    fun load(): String {
        log += "불러옴"
        return "새 값"
    }

    val value = cached ?: load()             // 왼쪽이 null일 때만 오른쪽을 계산한다
    log += value
    return log
}
// endregion

// region safe-assignment
fun safeAssignment(order: Order?): List<String> {
    val log = mutableListOf<String>()
    fun writeMemo(): String {
        log += "메모 작성"
        return "문 앞에 놓아 주세요"
    }

    order?.memo = writeMemo()                // order가 null이면 writeMemo()도 부르지 않는다
    log += order?.memo ?: "주문 없음"
    return log
}
// endregion

// region let
fun sendTo(phone: String?): String = phone?.let { "보냄: $it" } ?: "건너뜀"
// endregion

// region let-trap
fun letTrap(phone: String?): List<String> {
    val log = mutableListOf<String>()
    phone?.let {
        log += "보냄: $it"
        null                                 // 블록의 마지막 값이 null이면
    } ?: run { log += "번호 없음" }          // 오른쪽도 실행된다
    return log
}
// endregion

// region precedence
fun precedence(count: Int?): List<Int> = listOf(
    count ?: 0 + 1,                          // count ?: (0 + 1)
    (count ?: 0) + 1,
)
// endregion

// region assertions
fun lengthForced(text: String?): Int = text!!.length

fun lengthRequired(text: String?): Int = requireNotNull(text) { "제목을 입력해야 해요" }.length
// endregion
