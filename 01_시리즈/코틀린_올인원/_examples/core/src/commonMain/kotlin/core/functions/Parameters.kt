// 노트: 12-02_기본_인자와_이름_있는_인자
package core.functions

// region defaults
fun coffee(menu: String, size: String = "보통", shots: Int = 1, iced: Boolean = false): String =
    "${if (iced) "차가운" else "따뜻한"} $menu, $size, 샷 $shots"
// endregion

// region calls
fun coffeeCalls(): List<String> = listOf(
    coffee("라테"),
    coffee("라테", "큰 것"),
    coffee("라테", iced = true),                      // 가운데를 건너뛰려면 이름을 쓴다
    coffee(shots = 2, menu = "모카"),                 // 이름을 쓰면 순서를 바꿔도 된다
)
// endregion

// region evaluated-each-call
var ticketNumber: Int = 0

fun nextTicket(): Int {
    ticketNumber += 1
    return ticketNumber
}

fun issue(name: String, number: Int = nextTicket()): String = "$name: ${number}번"

fun issueThree(): List<String> {
    ticketNumber = 0
    return listOf(issue("다온"), issue("하람", number = 77), issue("지우"))
}
// endregion

// region refers-earlier
fun rectangle(width: Int, height: Int = width): String = "$width x $height"
// endregion

// region vararg
fun joinTags(vararg tags: String, separator: String = " "): String =
    tags.joinToString(separator) { "#$it" }

fun varargCalls(): List<String> {
    val saved = arrayOf("여행", "제주")
    return listOf(
        joinTags("코틀린"),
        joinTags("코틀린", "공부", separator = ", "),
        joinTags("기록", *saved, "바다"),              // *는 배열을 풀어서 하나씩 넘긴다
        joinTags(),
    )
}
// endregion

// region overload-or-default
fun report(title: String): String = "제목만: $title"
fun report(title: String, pages: Int = 1): String = "$title ${pages}쪽"

fun overloadWins(): List<String> = listOf(report("보고서"), report("보고서", 3))
// endregion

// region argument-order
fun argumentOrder(): List<String> {
    val log = mutableListOf<String>()
    fun value(name: String, result: Int): Int {
        log += name
        return result
    }

    fun subtract(from: Int, amount: Int): Int = from - amount

    val result = subtract(amount = value("amount", 3), from = value("from", 10))
    log += "결과 $result"
    return log
}
// endregion
