// 실습 정답: 예외와 오류 모델링 (안내 실습_19_예외와_오류_모델링, 해설 해설_19_예외와_오류_모델링)
package exercise.errors

fun parsePercent(text: String): Int {
    val percent = try {
        text.trim().toInt()
    } catch (e: NumberFormatException) {
        throw IllegalArgumentException("숫자가 아니에요: '$text'", e)
    }
    require(percent in 0..100) { "0에서 100 사이여야 해요: '$text'" }
    return percent
}

class Elevator(private val topFloor: Int) {
    var floor: Int = 1
        private set
    private var isDoorOpen = false

    init {
        require(topFloor >= 2) { "2층 이상이어야 해요: $topFloor" }
    }

    fun openDoor() {
        isDoorOpen = true
    }

    fun closeDoor() {
        isDoorOpen = false
    }

    fun moveTo(target: Int) {
        require(target in 1..topFloor) { "1층부터 ${topFloor}층까지예요: $target" }
        check(!isDoorOpen) { "문이 열려 있어요" }
        floor = target
    }
}

fun <T> retry(times: Int, block: (attempt: Int) -> T): T {
    require(times >= 1) { "한 번은 해 봐야 해요: $times" }
    for (attempt in 1..<times) {
        try {
            return block(attempt)
        } catch (_: Exception) {
            continue
        }
    }
    return block(times)
}

interface LineReader : AutoCloseable {
        fun next(): String?
}

interface LineWriter : AutoCloseable {
    fun write(line: String)
}

fun copyLines(openReader: () -> LineReader, openWriter: () -> LineWriter): Int =
    openReader().use { reader ->
        openWriter().use { writer ->
            var count = 0
            while (true) {
                val line = reader.next() ?: break
                writer.write(line)
                count++
            }
            count
        }
    }

fun averageOf(text: String): Result<Double> = runCatching {
    require(text.isNotBlank()) { "빈 글이에요" }
    text.split(",").map { it.trim().toInt() }.average()
}

sealed interface SignUp {
    data class Welcome(val name: String, val age: Int) : SignUp

    data class NameTaken(val name: String) : SignUp

    data class BadInput(val problems: List<String>) : SignUp
}

fun signUp(name: String, ageText: String, taken: Set<String>): SignUp {
    val trimmed = name.trim()
    val age = ageText.trim().toIntOrNull()
    val problems = buildList {
        if (trimmed.isEmpty()) add("이름이 비었어요")
        if (age == null) add("나이가 숫자가 아니에요") else if (age < 14) add("14살부터예요")
    }
    return when {
        problems.isNotEmpty() || age == null -> SignUp.BadInput(problems)
        trimmed in taken -> SignUp.NameTaken(trimmed)
        else -> SignUp.Welcome(trimmed, age)
    }
}

class ServerDownException(cause: Throwable? = null) : Exception("서버에 닿지 않아요", cause)

class NoSuchMemberException(val id: Int) : Exception("회원이 없어요: $id")

fun interface MemberServer {
        fun nameOf(id: Int): String
}

sealed interface MemberLookup {
    data class Found(val name: String) : MemberLookup

    data class NotFound(val id: Int) : MemberLookup

    data object Unreachable : MemberLookup
}

fun lookUpMember(server: MemberServer, id: Int): MemberLookup = try {
    MemberLookup.Found(server.nameOf(id))
} catch (_: ServerDownException) {
    MemberLookup.Unreachable
} catch (e: NoSuchMemberException) {
    MemberLookup.NotFound(e.id)
}
