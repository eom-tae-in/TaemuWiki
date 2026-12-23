// 맵과 집합 (노트 18-08_맵과_집합)
package core.collections

// region smallest
val stock: Map<String, Int> = mapOf("빵" to 3, "우유" to 0)

fun lookUp(): List<Any?> = listOf(
    stock["빵"],
    stock["치즈"],
    stock.getOrElse("치즈") { -1 },
    "우유" in stock,
)
// endregion

// region map-operations
val soldOut: Set<String> = stock.filterValues { it == 0 }.keys
val doubled: Map<String, Int> = stock.mapValues { (_, count) -> count * 2 }
val restocked: Map<String, Int> = stock + ("우유" to 10) - "빵"
val lines: List<String> = stock.map { (name, count) -> "$name $count" }
// endregion

// region get-or-put
class Index {
    private val pages = mutableMapOf<String, MutableList<Int>>()

    fun add(word: String, page: Int) {
        pages.getOrPut(word) { mutableListOf() } += page
    }

    fun pagesOf(word: String): List<Int> = pages[word].orEmpty().toList()
}
// endregion

// region null-value
fun nullValue(): List<Any?> {
    val answers = mutableMapOf<String, Int?>("1번" to null)
    val present = "1번" in answers
    val looked = answers["1번"]
    val put = answers.getOrPut("1번") { 5 }
    return listOf(present, looked, put, answers["1번"])
}
// endregion

// region set-operations
val mine: Set<String> = setOf("시", "소설", "개발")
val yours: Set<String> = setOf("개발", "역사")

fun setOperations(): List<Set<String>> = listOf(
    mine union yours,
    mine intersect yours,
    mine subtract yours,
)
// endregion

// region distinct
val distinctTags: List<String> = allTags.distinct()
val oneBookPerAuthor: List<Book> = books.distinctBy { it.author }
// endregion

// region hash-key
data class Point(val x: Int, val y: Int)

class PlainPoint(val x: Int, val y: Int)

fun hashKeys(): Pair<Int, Int> = setOf(Point(1, 2), Point(1, 2)).size to setOf(PlainPoint(1, 2), PlainPoint(1, 2)).size
// endregion

// region lost-key
data class Tag(var name: String)

fun lostKey(): List<Boolean> {
    val tag = Tag("시")
    val tags = hashSetOf(tag)
    tag.name = "소설"
    return listOf(tag in tags, Tag("시") in tags, tags.first() == tag)
}
// endregion
