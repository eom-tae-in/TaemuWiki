// 노트: 06-02_데이터_형식과_JSON
package core.foundations

// region dish
data class Dish(val name: String, val price: Int, val tags: List<String>, val soldOut: Boolean)
// endregion

// region csv
fun Dish.toCsv(): String = "$name,$price,${tags.joinToString(" ")},$soldOut"
// endregion

// region naive
fun naiveJson(name: String): String = """{"name": "$name"}"""
// endregion

// region text
fun jsonText(text: String): String = buildString {
    append('"')
    for (letter in text) when {
        letter == '"' || letter == '\\' -> append('\\').append(letter)
        letter == '\n' -> append("\\n")
        letter < ' ' -> append("\\u").append(letter.code.toString(16).padStart(4, '0'))
        else -> append(letter)
    }
    append('"')
}
// endregion

// region json
fun Dish.toJson(): String {
    val tagTexts = tags.joinToString(prefix = "[", postfix = "]") { jsonText(it) }
    return """{"name": ${jsonText(name)}, "price": $price, "tags": $tagTexts, "soldOut": $soldOut}"""
}
// endregion
