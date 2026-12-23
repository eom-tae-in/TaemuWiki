// 체크포인트: 콘솔 가계부 (노트 00-04_프로그래밍_입문_경로, 안내 실습_00_콘솔_가계부)
package exercise.ledger

/** 한 줄을 적은 결과 */
sealed interface AddResult {
    data object Added : AddResult

    data class Rejected(val reason: String) : AddResult
}

/**
 * 가계부. 바깥에서 쓰는 이름은 이것뿐이고, 안쪽의 타입과 함수는 스스로 설계한다.
 *
 * 한 줄의 모양은 `날짜 | 종류 | 금액 | 내용`이고, 달은 "2026-12"처럼 적는다. 자세한 규칙은 안내 노트에 있다.
 */
class Ledger {
    /** 한 줄을 읽어 적는다. 규칙에 어긋나면 적지 않고 까닭을 돌려준다 */
    fun add(line: String): AddResult = TODO("1단계")

    /** 그달의 거래를 날짜 순서로. 같은 날은 적은 순서대로 */
    fun lines(month: String): List<String> = TODO("2단계")

    /** 그달에 들어온 돈. 이체는 세지 않는다 */
    fun income(month: String): Long = TODO("3단계")

    /** 그달에 나간 돈. 이체는 세지 않는다 */
    fun expense(month: String): Long = TODO("3단계")

    /** 그달의 분류별 지출. 많이 쓴 순서, 같으면 분류 이름 순서 */
    fun expenseByCategory(month: String): List<Pair<String, Long>> = TODO("3단계")

    /** 그달에 가장 많이 쓴 분류. 지출이 없으면 null */
    fun topCategory(month: String): String? = TODO("3단계")

    /** 그달의 보고서 */
    fun report(month: String): String = TODO("4단계")
}
