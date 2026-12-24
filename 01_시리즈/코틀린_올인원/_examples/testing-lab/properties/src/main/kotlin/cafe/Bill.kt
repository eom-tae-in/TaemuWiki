// 노트: 49-07. 계산서를 나누고 찍는 규칙.
package cafe

// region split-first
fun splitFirstTry(total: Int, people: Int): List<Int> = List(people) { total / people }
// endregion

// region split
fun split(total: Int, people: Int): List<Int> =
    List(people) { index -> total / people + if (index < total % people) 1 else 0 }
// endregion

// region receipt
fun receipt(items: List<Pair<String, Int>>): String = buildString {
    appendLine("== 다온 카페 ==")
    for ((menu, price) in items) appendLine("${menu.padEnd(6)}${price.toString().padStart(8)}")
    appendLine("합계".padEnd(6) + items.sumOf { it.second }.toString().padStart(8))
}
// endregion
