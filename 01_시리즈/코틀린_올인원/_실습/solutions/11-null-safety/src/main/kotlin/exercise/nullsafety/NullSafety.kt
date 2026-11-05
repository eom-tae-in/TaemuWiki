// 정답: 스마트 캐스트 (해설: 해설_11_null_안전성)
package exercise.nullsafety

import kotlin.math.PI

fun initial(name: String?): String {
    val trimmed = name?.trim()
    if (trimmed.isNullOrEmpty()) return "?"        // 계약 덕분에 아래에서 trimmed: String
    return trimmed.first().uppercase()
}

class Circle(val radius: Double)
class Rect(val width: Double, val height: Double)

fun area(shape: Any?): Double? = when (shape) {
    is Circle -> PI * shape.radius * shape.radius   // shape: Circle
    is Rect -> shape.width * shape.height           // shape: Rect
    else -> null
}

class Coupon(val percent: Int)
class Cart(var coupon: Coupon?, val total: Int)

fun payable(cart: Cart): Int {
    val coupon = cart.coupon ?: return cart.total   // var 프로퍼티는 지역 val로 한 번 읽는다
    return cart.total * (100 - coupon.percent) / 100
}

fun parsePort(text: String?): Int? {
    val number = text?.trim()?.toIntOrNull() ?: return null
    return if (number in 1..65535) number else null
}
