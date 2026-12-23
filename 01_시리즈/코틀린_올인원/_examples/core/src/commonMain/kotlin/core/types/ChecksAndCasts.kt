// 노트: 10-04_타입_검사와_캐스트
package core.types

// region is-check
fun sizeOf(value: Any): Int {
    if (value is String) return value.length
    if (value is Collection<*>) return value.size
    if (value !is Int) return -1
    return value
}
// endregion

// region cast
fun castOrThrow(value: Any): String = value as String

fun castOrNull(value: Any?): String? = value as? String

fun nameOf(value: Any?): String = value as? String ?: "이름 없음"
// endregion

// region upcast
fun upcastIsFree(text: String): Any {
    val sequence: CharSequence = text
    val anything: Any = sequence
    return anything
}
// endregion

// region settings
fun readSettings(raw: Map<String, Any?>): String {
    val user = raw["user"] as? String ?: "손님"
    val retries = raw["retries"] as? Int ?: 3
    val tags = (raw["tags"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
    return "$user, 재시도 ${retries}번, 태그 $tags"
}
// endregion

// region polymorphism
interface Shape {
    val area: Double
}

class Square(val side: Double) : Shape {
    override val area get() = side * side
}

class Rectangle(val width: Double, val height: Double) : Shape {
    override val area get() = width * height
}

fun areaByChecking(shape: Any): Double = when (shape) {
    is Square -> shape.side * shape.side
    is Rectangle -> shape.width * shape.height
    else -> error("모르는 도형")
}

fun totalArea(shapes: List<Shape>): Double = shapes.sumOf { it.area }
// endregion

// region unchecked
@Suppress("UNCHECKED_CAST")
fun pretendStrings(values: List<Any>): List<String> = values as List<String>

fun onlyStrings(values: List<Any>): List<String> = values.filterIsInstance<String>()
// endregion
