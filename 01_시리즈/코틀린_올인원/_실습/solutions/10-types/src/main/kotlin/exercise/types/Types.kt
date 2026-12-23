package exercise.types

import kotlin.math.abs

fun describe(value: Any?): String = when (value) {
    null -> "없음"
    is Int -> "정수 $value"
    "" -> "빈 글자"
    is String -> "글자 ${value.length}자"
    is List<*> -> "목록 ${value.size}개"
    else -> "모름"
}

fun midpoint(low: Int, high: Int): Int = ((low.toLong() + high) / 2).toInt()

fun nearlyEqual(a: Double, b: Double, tolerance: Double): Boolean = a == b || abs(a - b) <= tolerance

class BookNumber(val text: String) {
    private val digits = text.replace("-", "")

    override fun equals(other: Any?): Boolean = other is BookNumber && digits == other.digits
    override fun hashCode(): Int = digits.hashCode()
}

fun readPort(settings: Map<String, Any?>): Int {
    val port = when (val raw = settings["port"]) {
        is Int -> raw
        is String -> raw.toIntOrNull() ?: configError("숫자가 아니에요: $raw")
        else -> configError("port가 필요해요")
    }
    return if (port in 1..65_535) port else configError("범위를 벗어났어요: $port")
}

fun configError(message: String): Nothing = throw IllegalArgumentException(message)
