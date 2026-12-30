// 노트: 09-99_기본_문법과_제어_흐름_복습
package core.basics

// region quiz-mixed
fun quizMixed(): String {
    val prices = mutableListOf(1_000, 2_500)
    val shown = prices
    prices.add(500)
    var total = 0
    for (price in shown) total += price
    return "${shown.size}개, 평균 ${total / shown.size}원"
}
// endregion

// region quiz-order
fun quizOrder(n: Int): String = when {
    n % 2 == 0 -> "짝수"
    n % 6 == 0 -> "6의 배수"
    n < 0 -> "음수"
    else -> "홀수"
}
// endregion

// region quiz-loop
fun quizLoop(): String {
    var text = ""
    for (i in 10 downTo 1 step 3) {
        if (i == 7) continue
        text += "$i "
        if (i < 5) break
    }
    return text.trim()
}
// endregion

// region report
class Sale(val item: String, val price: Int, val count: Int)

fun salesReport(sales: List<Sale>, goal: Int): String {
    var total = 0
    val lines = buildString {
        for ((index, sale) in sales.withIndex()) {
            if (sale.count == 0) continue
            val amount = sale.price * sale.count
            total += amount
            appendLine("${index + 1}. ${sale.item} ${amount}원")
        }
    }
    val result = when {
        total >= goal -> "목표 달성"
        total >= goal / 2 -> "절반 넘음"
        else -> "더 힘내요"
    }
    return lines + "합계 ${total}원, $result"
}
// endregion
