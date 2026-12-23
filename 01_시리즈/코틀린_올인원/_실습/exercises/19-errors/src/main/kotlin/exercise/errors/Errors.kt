// 실습: 예외와 오류 모델링 (노트 19-99_예외와_오류_모델링_복습, 안내 실습_19_예외와_오류_모델링)
package exercise.errors

/**
 * 1. "35"처럼 적힌 백분율을 0..100의 수로 바꾼다.
 *
 * 숫자가 아니거나 범위 밖이면 IllegalArgumentException을 던진다. 메시지에 받은 글이 들어 있고,
 * 숫자가 아닐 때는 원인(cause)이 NumberFormatException이다.
 */
fun parsePercent(text: String): Int = TODO("1번 문제")

/**
 * 2. 승강기. 처음에는 1층에 있고 문이 닫혀 있다.
 *
 * 1..topFloor 밖의 층은 IllegalArgumentException, 문이 열린 채로 움직이려 하면 IllegalStateException이다.
 * 실패한 뒤에도 floor는 그대로다. topFloor가 2보다 작으면 만들 수 없다(IllegalArgumentException).
 */
class Elevator(private val topFloor: Int) {
    var floor: Int = 1
        private set

    fun openDoor(): Unit = TODO("2번 문제")

    fun closeDoor(): Unit = TODO("2번 문제")

    fun moveTo(target: Int): Unit = TODO("2번 문제")
}

/**
 * 3. block을 많아야 times번 해 본다. 성공하면 그 값을 돌려준다.
 *
 * 다 실패하면 마지막 예외를 던진다. Exception만 다시 시도하고, Error는 바로 밖으로 나가게 둔다.
 * times가 1보다 작으면 IllegalArgumentException이다.
 */
fun <T> retry(times: Int, block: (attempt: Int) -> T): T = TODO("3번 문제")

interface LineReader : AutoCloseable {
    /** 다음 줄. 끝이면 null */
    fun next(): String?
}

interface LineWriter : AutoCloseable {
    fun write(line: String)
}

/**
 * 4. 모든 줄을 옮기고 옮긴 줄 수를 돌려준다.
 *
 * 읽는 쪽을 먼저 열고, 쓰는 쪽을 나중에 연다. 어떻게 끝나든 연 것은 모두 닫는다. 나중에 연 것을 먼저 닫는다.
 */
fun copyLines(openReader: () -> LineReader, openWriter: () -> LineWriter): Int = TODO("4번 문제")

/** 5. "3, 4, 8"의 평균. 비었거나 숫자가 아닌 칸이 있으면 실패를 담은 Result. 예외를 밖으로 던지지 않는다 */
fun averageOf(text: String): Result<Double> = TODO("5번 문제")

sealed interface SignUp {
    data class Welcome(val name: String, val age: Int) : SignUp

    data class NameTaken(val name: String) : SignUp

    data class BadInput(val problems: List<String>) : SignUp
}

/**
 * 6. 가입 신청을 살핀다.
 *
 * 이름이 비었으면 "이름이 비었어요", 나이가 숫자가 아니면 "나이가 숫자가 아니에요", 14보다 작으면 "14살부터예요".
 * 문제는 처음 하나에서 멈추지 말고 이 순서로 모두 모은다. 입력이 올바른데 이미 있는 이름이면 NameTaken이다.
 * 이름의 앞뒤 빈칸은 없앤다.
 */
fun signUp(name: String, ageText: String, taken: Set<String>): SignUp = TODO("6번 문제")

class ServerDownException(cause: Throwable? = null) : Exception("서버에 닿지 않아요", cause)

class NoSuchMemberException(val id: Int) : Exception("회원이 없어요: $id")

fun interface MemberServer {
    /** @throws ServerDownException 서버에 닿지 않으면. @throws NoSuchMemberException 그런 회원이 없으면 */
    fun nameOf(id: Int): String
}

sealed interface MemberLookup {
    data class Found(val name: String) : MemberLookup

    data class NotFound(val id: Int) : MemberLookup

    data object Unreachable : MemberLookup
}

/** 7. 서버의 두 예외를 값으로 바꾼다. 그 밖의 예외는 버그이니 그대로 지나가게 둔다 */
fun lookUpMember(server: MemberServer, id: Int): MemberLookup = TODO("7번 문제")
