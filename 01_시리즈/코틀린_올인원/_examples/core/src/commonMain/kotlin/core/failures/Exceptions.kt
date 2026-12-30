// 예외 처리 기초: throw, try, catch, finally (노트 19-01_예외_처리_기초)
package core.failures

// region smallest
fun parseAge(text: String): Int {
    val age = text.toInt()
    if (age < 0) throw IllegalArgumentException("나이는 0 이상이에요: $age")
    return age
}

fun describeAge(text: String): String = try {
    "${parseAge(text)}살"
} catch (e: NumberFormatException) {
    "숫자가 아니에요"
} catch (e: IllegalArgumentException) {
    "안 되는 값이에요. ${e.message}"
}
// endregion

// region unwinding
fun openShop(beans: Int, log: MutableList<String>): String {
    log += "가게 열기"
    return try {
        takeOrder(beans, log)
    } catch (e: IllegalStateException) {
        log += "잡음: ${e.message}"
        "주문 실패"
    } finally {
        log += "가게 닫기"
    }
}

fun takeOrder(beans: Int, log: MutableList<String>): String {
    log += "주문 받기"
    try {
        val coffee = brew(beans, log)
        log += "건네주기"
        return coffee
    } finally {
        log += "주문대 치우기"
    }
}

fun brew(beans: Int, log: MutableList<String>): String {
    log += "원두 확인"
    if (beans == 0) throw IllegalStateException("원두가 없어요")
    return "커피"
}
// endregion

// region custom
class OrderFailedException(val orderId: Int, cause: Throwable) : Exception("주문 $orderId 실패", cause)

fun placeOrder(orderId: Int, countText: String): Int = try {
    countText.toInt()
} catch (e: NumberFormatException) {
    throw OrderFailedException(orderId, e)
}
// endregion

// region finally-value
fun finallyDoesNotChangeResult(): Int {
    var stock = 1
    try {
        return stock
    } finally {
        stock = 99
    }
}
// endregion

// region family
fun familyOf(error: Throwable): String = when (error) {
    is NumberFormatException -> "NumberFormatException"
    is IllegalArgumentException -> "IllegalArgumentException"
    is RuntimeException -> "RuntimeException"
    is Exception -> "Exception"
    else -> "Error 쪽"
}
// endregion

fun divide(total: Int, people: Int): Int = total / people
