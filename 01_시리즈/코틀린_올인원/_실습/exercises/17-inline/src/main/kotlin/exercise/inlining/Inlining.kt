// 실습: inline 함수 (노트 17-99_inline_함수_복습, 안내 실습_17_inline_함수)
package exercise.inlining

inline fun <T> withBell(log: MutableList<String>, block: () -> T): T {
    log += "딩동"
    val result = block()
    log += "댕동"
    return result
}

fun ringTwice(log: MutableList<String>): Int {
    val first = withBell(log) { log += "문 열기"; 1 }
    return withBell(log) { first + 1 }
}

/** 1. ringTwice를 손으로 펼친 것. withBell도, 다른 함수도, 람다도 쓰지 않는다. 결과와 기록이 ringTwice와 같아야 한다 */
fun ringTwiceExpanded(log: MutableList<String>): Int = TODO("1번 문제")

/** 2. 금지된 낱말이 나오면 그 낱말을 곧바로 돌려준다. 빈 낱말은 건너뛰고, 나머지는 seen에 담는다. 끝까지 없으면 null. words.forEach로 쓴다 */
fun firstBanned(words: List<String>, banned: Set<String>, seen: MutableList<String>): String? = TODO("2번 문제")

class Door {
    var open: Boolean = false
}

/** 3. 문을 열고 block을 부르고 닫는다. block이 return으로 나가거나 예외를 던져도 닫혀야 한다. 부르는 쪽에서 return을 쓸 수 있어야 한다 */
inline fun <T> Door.whileOpen(block: () -> T): T = TODO("3번 문제")

/** 3. whileOpen의 블록 안에서 곧바로 return 한다 */
fun peek(door: Door): String = TODO("3번 문제")

class Inbox {
    private val handlers = mutableListOf<(String) -> Unit>()

    fun subscribe(handler: (String) -> Unit) {
        handlers += handler
    }

    fun deliver(message: String) = handlers.forEach { it(message) }
}

/** 4. describe의 결과를 돌려주고, handler를 inbox에 등록한다. handler는 나중에 불린다. 필요한 매개변수에만 noinline이나 crossinline을 붙인다 */
inline fun register(inbox: Inbox, describe: () -> String, noinline handler: (String) -> Unit): String = TODO("4번 문제")

/** 5. "앞" 표시, handler, "뒤" 표시를 차례로 하는 처리기를 inbox에 등록한다. handler의 몸은 등록하는 람다 안에 펼쳐진다 */
inline fun registerMarked(inbox: Inbox, log: MutableList<String>, crossinline handler: (String) -> Unit): Unit = TODO("5번 문제")

/** 6. 열쇠마다 한 번만 만드는 저장소. getOrMake는 inline으로 두고, make는 없을 때만 부른다. 빈 열쇠는 IllegalArgumentException. 상태는 private으로 숨긴다 */
class Store {
    val made: Int get() = TODO("6번 문제")

    inline fun getOrMake(key: String, make: () -> String): String = TODO("6번 문제")
}
