// 05-04 오류 메시지와 API 문서 읽기 — 스택 트레이스를 읽는 연습용 프로그램
// 노트가 이 파일의 줄 번호를 인용해요. 줄이 바뀌면 ErrorReadingJvmTest가 알려 줘요.
package core.foundations.tools

// region receipt
data class Item(val name: String, val price: Int)

fun parsePrice(text: String): Int = text.trim().toInt()

fun parseItem(line: String): Item {
    val (name, price) = line.split(",")
    return Item(name, parsePrice(price))
}

fun totalPrice(lines: List<String>): Int {
    var total = 0
    for (line in lines) total += parseItem(line).price
    return total
}
// endregion

// region wrapped
fun loadReceipt(orderId: Int, lines: List<String>): Int =
    try {
        totalPrice(lines)
    } catch (e: NumberFormatException) {
        throw IllegalStateException("주문 ${orderId}번의 합계를 계산하지 못했어요", e)   // e: 진짜 원인을 함께 넘긴다
    }
// endregion

// region fixed
/** 고친 뒤: 어느 줄의 무엇이 문제인지 메시지에 담는다. */
fun parsePriceChecked(line: String): Int {
    val price = line.substringAfter(",", missingDelimiterValue = "").trim()
    return requireNotNull(price.toIntOrNull()) { "가격이 숫자가 아니에요: \"$line\"" }
}
// endregion
