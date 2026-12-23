// Nothing과 사전 조건 검사 (노트 19-03_Nothing과_사전_조건_검사)
package core.failures

// region smallest
class Wallet(initial: Int) {
    var balance: Int = initial
        private set
    private var locked = false

    init {
        require(initial >= 0) { "처음 금액은 0 이상이어야 해요: $initial" }
    }

    fun lock() {
        locked = true
    }

    fun spend(amount: Int) {
        require(amount > 0) { "쓸 금액은 0보다 커야 해요: $amount" }
        check(!locked) { "잠긴 지갑이에요" }
        check(amount <= balance) { "잔액이 모자라요: $balance < $amount" }
        balance -= amount
    }
}
// endregion

// region nothing
fun fail(message: String): Nothing = throw IllegalArgumentException(message)

fun nameLength(name: String?): Int {
    val sure = name ?: fail("이름이 필요해요")
    return sure.length
}
// endregion

// region error-in-when
fun shippingFee(zone: String): Int = when (zone) {
    "서울" -> 3_000
    "제주" -> 6_000
    else -> error("모르는 지역이에요: $zone")
}
// endregion

// region smart-cast
fun shout(text: String?): String {
    require(text != null) { "글이 필요해요" }
    return text.uppercase()
}

fun firstWord(text: String?): String {
    val sure = requireNotNull(text) { "글이 필요해요" }
    return sure.substringBefore(' ')
}
// endregion

// region todo
fun refund(orderId: Int): Int = TODO("주문 $orderId 환불은 아직이에요")
// endregion

// region lazy-message
fun checkAll(numbers: List<Int>, log: MutableList<String>) {
    require(numbers.isNotEmpty()) {
        log += "메시지 만들기"
        "비었어요"
    }
}
// endregion
