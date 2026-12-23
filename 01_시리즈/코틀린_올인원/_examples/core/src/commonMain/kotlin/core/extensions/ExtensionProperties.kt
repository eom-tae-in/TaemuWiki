// 노트: 16-02_확장_프로퍼티
package core.extensions

// region smallest
val String.wordCount: Int
    get() = split(" ").count { it.isNotBlank() }

val counted: Int = "코틀린 확장 프로퍼티".wordCount
// endregion

// region mutable
class Volume(var percent: Int)

var Volume.ratio: Double
    get() = percent / 100.0
    set(value) {
        percent = (value * 100).toInt().coerceIn(0, 100)
    }

fun ratioExample(): Pair<Int, Double> {
    val volume = Volume(30)
    volume.ratio = 0.5
    return volume.percent to volume.ratio
}
// endregion

// region generic
val <T> List<T>.middle: T?
    get() = getOrNull(size / 2)
// endregion

// region computed-each-time
class Notes(val lines: MutableList<String>)

val Notes.longest: String?
    get() = lines.maxByOrNull { it.length }

fun freshExample(): List<String?> {
    val notes = Notes(mutableListOf("가나"))
    val before = notes.longest
    notes.lines += "가나다라"
    return listOf(before, notes.longest)
}
// endregion
