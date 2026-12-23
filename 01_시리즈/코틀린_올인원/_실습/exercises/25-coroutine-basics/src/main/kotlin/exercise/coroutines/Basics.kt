// 실습: 코루틴 기초 (노트 25-99_코루틴_기초_복습, 안내 실습_25_코루틴_기초)
package exercise.coroutines

import kotlin.coroutines.CoroutineContext

/**
 * 1. block을 실행하고 결과를 돌려준다. 실행 전에 "이름 시작", 끝나면 "이름 끝"을 log에 더한다.
 *
 * block이 예외를 던지면 "이름 실패"를 더하고 같은 예외를 다시 던진다.
 */
suspend fun <T> logged(log: MutableList<String>, name: String, block: suspend () -> T): T = TODO("1번 문제")

/** 2. 물건들의 값을 한꺼번에 물어봐서 더한다. 물건이 몇 개든 가장 오래 걸리는 한 번만큼만 걸린다 */
suspend fun totalPrice(items: List<String>, priceOf: suspend (String) -> Int): Int = TODO("2번 문제")

interface Library {
    suspend fun findMember(name: String): Int

    suspend fun borrowed(memberId: Int): List<String>

    suspend fun lateFee(memberId: Int): Int
}

/**
 * 3. 회원을 찾은 다음, 빌린 책과 연체료를 겹쳐서 물어본다.
 *
 * 결과 모양: "하늘: 코틀린, 자바 / 500원"
 */
suspend fun memberCard(library: Library, name: String): String = TODO("3번 문제")

class NoSeat(message: String) : Exception(message)

/**
 * 4. 자리들을 한꺼번에 예약한다. 하나라도 NoSeat로 실패하면 나머지 예약도 멈추고 null을 돌려준다.
 *
 * 모두 되면 예약 번호를 seats의 순서대로 돌려준다. NoSeat가 아닌 예외는 그대로 던진다.
 */
suspend fun reserveAll(seats: List<String>, reserve: suspend (String) -> Int): List<Int>? = TODO("4번 문제")

/**
 * 5. 1초마다 seconds가 1씩 늘어나는 초시계.
 *
 * start는 바로 돌아온다. 이미 돌고 있을 때 start를 또 불러도 두 배로 빨라지지 않는다. pause 뒤에 start를 부르면
 * 멈춘 값에서 이어 간다. close 뒤에는 start를 불러도 움직이지 않는다.
 */
class Stopwatch(context: CoroutineContext) : AutoCloseable {
    val seconds: Int get() = TODO("5번 문제")

    fun start(): Unit = TODO("5번 문제")

    fun pause(): Unit = TODO("5번 문제")

    override fun close(): Unit = TODO("5번 문제")
}
