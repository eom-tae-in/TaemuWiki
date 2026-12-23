// 문자열 처리와 정규식 (노트 18-12_문자열_처리와_정규식)
package core.collections

// region smallest
fun parseLine(line: String): Pair<String, Int>? {
    val name = line.substringBefore('=', missingDelimiterValue = "").trim()
    val value = line.substringAfter('=').trim().toIntOrNull()
    return if (name.isEmpty() || value == null) null else name to value
}
// endregion

// region split-join
fun tidy(line: String): String = line.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
// endregion

// region pad
fun row(name: String, price: Int): String = name.padEnd(6, '.') + price.toString().padStart(6)
// endregion

// region build-string
fun table(rows: List<Pair<String, Int>>): String = buildString {
    appendLine("[영수증]")
    for ((name, price) in rows) appendLine(row(name, price))
    append("합계 ").append(rows.sumOf { it.second })
}
// endregion

// region regex-find
private val phone = Regex("""(\d{3})-(\d{4})-(\d{4})""")

fun middleNumbers(text: String): List<String> = phone.findAll(text).map { it.groupValues[2] }.toList()

fun hidePhones(text: String): String = phone.replace(text) { match -> "${match.groupValues[1]}-****-${match.groupValues[3]}" }
// endregion

// region regex-whole
fun isPhone(text: String): Boolean = phone.matches(text)

fun hasPhone(text: String): Boolean = phone.containsMatchIn(text)
// endregion

// region destructured
private val date = Regex("""(?<year>\d{4})-(?<month>\d{2})""")

fun readMonth(text: String): String? {
    val match = date.find(text) ?: return null
    val (year, month) = match.destructured
    return "${year}년 ${month.toInt()}월"
}

fun readYear(text: String): String? = date.find(text)?.groups?.get("year")?.value
// endregion

// region split-regex
fun splitByDot(text: String): Pair<List<String>, List<String>> = text.split(".") to text.split(Regex("."))
// endregion

// region length
val thumbsUp: Int = "👍".length
val firstTwo: String = "가나다".take(2)
// endregion
