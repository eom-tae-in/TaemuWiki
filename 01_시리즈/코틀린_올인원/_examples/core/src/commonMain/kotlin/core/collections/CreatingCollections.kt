// 컬렉션 만들기 (노트 18-02_컬렉션_만들기)
package core.collections

// region smallest
val fruits: List<String> = listOf("사과", "배")
val primes: Set<Int> = setOf(2, 3, 5, 3)
val prices: Map<String, Int> = mapOf("사과" to 1_000, "배" to 2_000)
// endregion

// region empty
val nothing: List<String> = emptyList()
val basket = mutableListOf<String>()

fun find(query: String?): List<String> = if (query == null) emptyList() else fruits.filter { query in it }
// endregion

// region build-list
fun menu(isMember: Boolean, extras: List<String>): List<String> = buildList {
    add("홈")
    add("검색")
    if (isMember) add("내 정보")
    addAll(extras)
}
// endregion

// region list-of-not-null
fun address(city: String, street: String?, detail: String?): String = listOfNotNull(city, street, detail).joinToString(" ")
// endregion

// region initializer
val squares: List<Int> = List(5) { index -> index * index }
val board: List<MutableList<Char>> = List(3) { MutableList(3) { '.' } }
// endregion

// region shared-row
fun sharedRow(): List<List<Char>> {
    val row = MutableList(3) { '.' }
    val wrong = List(2) { row }
    wrong[0][0] = 'X'
    return wrong
}
// endregion

// region array-deque
fun lineUp(): List<String> {
    val line = ArrayDeque(listOf("가", "나"))
    line.addLast("다")
    val served = line.removeFirst()
    line.addFirst("급한 손님")
    return listOf(served) + line
}
// endregion
