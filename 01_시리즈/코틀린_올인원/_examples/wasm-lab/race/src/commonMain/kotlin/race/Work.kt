package race

// region numbers
fun intWork(): Int {
    var sum = 0
    for (i in 0..<50_000_000) sum = sum * 31 + i
    return sum
}

fun longWork(): Long {
    var sum = 0L
    for (i in 0..<20_000_000) sum = sum * 31 + i
    return sum
}
// endregion

// region objects
class Branch(val left: Branch?, val right: Branch?) {
    fun count(): Int = 1 + (left?.count() ?: 0) + (right?.count() ?: 0)
}

fun treeOf(depth: Int): Branch =
    if (depth == 0) Branch(null, null)
    else Branch(treeOf(depth - 1), treeOf(depth - 1))

fun treeWork(): Int = (1..20).sumOf { treeOf(16).count() }
// endregion

// region text
fun textWork(): Int {
    val text = buildString { repeat(500_000) { append(it).append(',') } }
    return text.split(',').size
}

data class Item(val name: String, val price: Int)

fun listWork(): Int = List(200_000) { Item("메뉴$it", it * 7_919 % 10_007) }
    .filter { it.price % 3 == 0 }
    .sortedBy { it.price }
    .groupBy { it.price % 100 }
    .values.sumOf { it.size }
// endregion
