// 노트: 50-01. 멈춰 세워 볼 계산서. 묶음이 품절된 줄에서 합계가 줄어든다.
package cafe

// region bill
data class Line(val menu: String, val price: Int, val count: Int)

fun total(lines: List<Line>): Int {
    var sum = 0
    for (line in lines) {
        val amount = line.price * line.count
        sum += amount
    }
    return sum
}

fun main() {
    val lines = listOf(Line("라떼", 4500, 2), Line("쿠키", 2000, -1), Line("모카", 5000, 1))
    println("합계 ${total(lines)}원")
}
// endregion
