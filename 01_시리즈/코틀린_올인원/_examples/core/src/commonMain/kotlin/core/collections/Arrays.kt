// 배열과 원시 타입 배열 (노트 18-11_배열과_원시_타입_배열)
package core.collections

// region smallest
val seatsArray: IntArray = IntArray(3)
val names: Array<String> = arrayOf("가", "나")
val evens: IntArray = IntArray(4) { it * 2 }

fun fill(): String {
    val seats = IntArray(3)
    seats[1] = 7
    return seats.joinToString()
}
// endregion

// region compare
fun compareArrays(): List<Boolean> {
    val left = intArrayOf(1, 2)
    val right = intArrayOf(1, 2)
    return listOf(left.equals(right), left.contentEquals(right), left.toList() == right.toList())
}
// endregion

// region nested
fun nestedArrays(): String {
    val grid = Array(2) { row -> IntArray(3) { column -> row * 3 + column } }
    return grid.contentDeepToString()
}
// endregion

// region vararg
fun longest(vararg words: String): String? = words.maxByOrNull { it.length }

fun spread(): String? {
    val some = arrayOf("나무", "바람개비")
    return longest("하늘", *some, "별")
}
// endregion

// region copy
fun grow(): String {
    val numbers = intArrayOf(3, 1, 2)
    val grown = numbers.copyOf(5)
    val part = numbers.copyOfRange(1, 3)
    numbers.sort()
    return "${numbers.contentToString()} ${grown.contentToString()} ${part.contentToString()}"
}
// endregion

// region convert
fun convert(): Pair<List<Int>, IntArray> {
    val list = intArrayOf(1, 2).toList()
    return list to list.toIntArray()
}
// endregion

// region data-class
data class Packet(val bytes: List<Byte>)

class RawPacket(private val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean = other is RawPacket && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()
}
// endregion
