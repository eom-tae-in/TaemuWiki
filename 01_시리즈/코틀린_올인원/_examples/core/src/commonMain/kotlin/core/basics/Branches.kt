// 노트: 09-06_if와_when
package core.basics

// region if-expression
fun ticketPrice(age: Int): Int = if (age < 19) 8_000 else 12_000

fun ticketPriceWithNotice(age: Int, notices: MutableList<String>): Int {
    val price = if (age < 19) {
        notices += "학생증을 보여 주세요"
        8_000
    } else {
        12_000
    }
    return price
}
// endregion

// region when-subject
fun season(month: Int): String = when (month) {
    12, 1, 2 -> "겨울"
    in 3..5 -> "봄"
    in 6..8 -> "여름"
    in 9..11 -> "가을"
    else -> "없는 달: $month"
}
// endregion

// region when-type
fun describe(value: Any?): String = when (value) {
    null -> "값이 없음"
    is String -> "글자 ${value.length}개"
    is List<*> -> "원소 ${value.size}개"
    else -> "그 밖의 값"
}
// endregion

// region when-no-subject
fun grade(score: Int): String = when {
    score >= 90 -> "A"
    score >= 80 -> "B"
    else -> "C"
}

fun gradeInWrongOrder(score: Int): String = when {
    score >= 80 -> "B"
    score >= 90 -> "A"
    else -> "C"
}
// endregion

// region when-variable
fun parsedLabel(input: String): String = when (val number = input.toIntOrNull()) {
    null -> "숫자가 아님"
    0 -> "영"
    else -> "두 배는 ${number * 2}"
}
// endregion

// region guard
sealed interface Payment
class Card(val approved: Boolean) : Payment
class Cash(val amount: Int) : Payment

fun payWith(payment: Payment, price: Int): String = when (payment) {
    is Card if payment.approved -> "카드로 결제했어요"
    is Card -> "카드가 거절됐어요"
    is Cash if payment.amount < price -> "${price - payment.amount}원이 모자라요"
    is Cash -> "거스름돈 ${payment.amount - price}원"
}
// endregion

// region exhaustive
enum class Role { ADMIN, MEMBER, GUEST }

fun homeMenu(role: Role): String = when (role) {
    Role.ADMIN -> "관리 화면"
    Role.MEMBER -> "내 화면"
    Role.GUEST -> "둘러보기"
}
// endregion

// region data-flow
fun editMenu(role: Role): String {
    if (role == Role.GUEST) return "로그인이 필요해요"
    return when (role) {
        Role.ADMIN -> "모든 글 고치기"
        Role.MEMBER -> "내 글 고치기"
    }
}
// endregion

// region else-takes-the-rest
fun deliveryWrong(isMember: Boolean, wrapping: Int): Int = if (isMember) 0 else 3_000 + wrapping

fun delivery(isMember: Boolean, wrapping: Int): Int = (if (isMember) 0 else 3_000) + wrapping
// endregion
