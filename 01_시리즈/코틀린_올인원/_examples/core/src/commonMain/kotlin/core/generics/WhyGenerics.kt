// 노트: 15-01_제네릭이_필요한_이유
package core.generics

// region one-per-type
class IntBox(val value: Int)

class TextBox(val value: String)
// endregion

// region any-box
class AnyBox(val value: Any)

fun anyBoxExample(): Int {
    val box = AnyBox("다온")
    val name = box.value as String
    return name.length
}
// endregion

// region any-box-mistake
fun nameLength(box: AnyBox): Int = (box.value as String).length

fun anyBoxMistake(): String =
    runCatching { nameLength(AnyBox(2026)) }.fold({ "길이 $it" }, { "실행하다가 멈춤" })
// endregion

// region smallest
class Box<T>(val value: T)

fun boxExample(): List<Int> {
    val name: Box<String> = Box("다온")
    val year: Box<Int> = Box(2026)
    return listOf(name.value.length, year.value + 1)
}
// endregion

// region relation
class Pantry<T> {
    private val items = mutableListOf<T>()

    fun put(item: T) {
        items += item
    }

    fun takeLast(): T? = items.removeLastOrNull()
}

fun pantryExample(): Int? {
    val pantry = Pantry<String>()
    pantry.put("사과")
    pantry.put("바나나")
    return pantry.takeLast()?.length
}
// endregion
