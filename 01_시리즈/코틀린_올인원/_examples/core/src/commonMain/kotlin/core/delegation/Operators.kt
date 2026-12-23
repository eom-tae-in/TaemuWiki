// 노트: 14-04_연산자_오버로딩_규약
package core.delegation

// region arithmetic
data class Won(val amount: Int) : Comparable<Won> {
    operator fun plus(other: Won): Won = Won(amount + other.amount)
    operator fun times(count: Int): Won = Won(amount * count)
    operator fun unaryMinus(): Won = Won(-amount)
    override operator fun compareTo(other: Won): Int = amount.compareTo(other.amount)
}

fun wonExamples(): List<Any> = listOf(
    Won(4_500) + Won(500) * 2,                              // 곱하기가 먼저
    -Won(300),
    Won(100) < Won(200),
    maxOf(Won(100), Won(200)),
)
// endregion

// region index-and-in
class Board(private val width: Int, height: Int) {
    private val cells = CharArray(width * height) { '.' }

    operator fun get(x: Int, y: Int): Char = cells[y * width + x]
    operator fun set(x: Int, y: Int, mark: Char) {
        cells[y * width + x] = mark
    }
    operator fun contains(mark: Char): Boolean = mark in cells.asList()
}

fun boardExamples(): List<Any> {
    val board = Board(3, 3)
    board[1, 2] = 'O'
    return listOf(board[1, 2], board[0, 0], 'O' in board, 'X' !in board)
}
// endregion

// region invoke-and-iterator
class Discount(private val percent: Int) {
    operator fun invoke(price: Int): Int = price * (100 - percent) / 100
}

class Countdown(private val from: Int) {
    operator fun iterator(): Iterator<Int> = (from downTo 1).iterator()
}

fun invokeAndIterator(): List<Any> {
    val tenPercent = Discount(10)
    val numbers = mutableListOf<Int>()
    for (n in Countdown(3)) numbers += n
    return listOf(tenPercent(5_000), numbers)
}
// endregion

// region range
data class Floor(val number: Int) : Comparable<Floor> {
    override fun compareTo(other: Floor): Int = number.compareTo(other.number)
    operator fun inc(): Floor = Floor(number + 1)
}

fun floors(): List<Any> {
    var floor = Floor(3)
    val before = floor++                                    // 새 객체를 변수에 다시 넣는다
    return listOf(before, floor, floor in Floor(1)..Floor(5))
}
// endregion

// region plus-assign
fun plusAssign(): List<List<String>> {
    var readOnly = listOf("가")
    val firstReadOnly = readOnly
    readOnly += "나"                                        // readOnly = readOnly + "나" : 새 목록

    val mutable = mutableListOf("가")
    val sameMutable = mutable
    mutable += "나"                                         // mutable.plusAssign("나") : 같은 목록
    return listOf(firstReadOnly, readOnly, sameMutable)
}
// endregion
