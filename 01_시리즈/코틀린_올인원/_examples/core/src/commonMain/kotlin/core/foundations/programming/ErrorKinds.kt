// 03-07 오류의 종류와 방어적 프로그래밍
package core.foundations.programming

// region runtime-errors
/** 컴파일은 되지만, 입력에 따라 실행 중에 실패할 수 있는 코드 */
fun parseCount(text: String): Int = text.toInt()          // "3"이면 3, "셋"이면 NumberFormatException

fun thirdOf(items: List<String>): String = items[2]       // 원소가 3개보다 적으면 IndexOutOfBoundsException
// endregion

// region logic-error
/** 논리 오류: 컴파일도 실행도 되지만 답이 틀렸다. 4로 나누어떨어지면 윤년이라고만 보았다. */
fun isLeapYearBuggy(year: Int): Boolean = year % 4 == 0

/** 고친 규칙: 4로 나누어떨어지되 100으로 나누어떨어지면 평년, 다만 400으로 나누어떨어지면 윤년 */
fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
// endregion

// region exception
/** 예외를 잡아 다른 값으로 바꾼다. try도 식이라 값을 돌려준다. */
fun parseCountOrZero(text: String): Int = try {
    text.toInt()
} catch (e: NumberFormatException) {
    0
}
// endregion

// region defensive
/** 방어적 프로그래밍: 함수 입구에서 입력을 검사하고, 틀리면 이유를 담아 바로 실패한다. */
fun withdraw(balance: Int, amount: Int): Int {
    require(amount > 0) { "출금액은 0보다 커야 해요: $amount" }
    require(amount <= balance) { "잔액이 부족해요: 잔액 $balance, 출금액 $amount" }
    val result = balance - amount
    check(result >= 0) { "잔액이 음수가 되었어요: $result" }   // 위 검사가 맞다면 실패할 일이 없는 내부 확인
    return result
}
// endregion

// region null-instead
/** 실패가 흔한 입력(사용자가 친 글자)은 예외 대신 null로 "없음"을 알린다. */
fun parseCountOrNull(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it >= 0 }
// endregion
