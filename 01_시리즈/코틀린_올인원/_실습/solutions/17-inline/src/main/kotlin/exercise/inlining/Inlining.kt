// 실습 정답: inline 함수 (안내 실습_17_inline_함수, 해설 해설_17_inline_함수)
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

fun ringTwiceExpanded(log: MutableList<String>): Int {
    log += "딩동"
    log += "문 열기"
    val first = 1
    log += "댕동"
    log += "딩동"
    val second = first + 1
    log += "댕동"
    return second
}

fun firstBanned(words: List<String>, banned: Set<String>, seen: MutableList<String>): String? {
    words.forEach { word ->
        if (word.isEmpty()) return@forEach
        if (word in banned) return word
        seen += word
    }
    return null
}

class Door {
    var open: Boolean = false
}

inline fun <T> Door.whileOpen(block: () -> T): T {
    open = true
    try {
        return block()
    } finally {
        open = false
    }
}

fun peek(door: Door): String {
    door.whileOpen { return if (door.open) "열린 채로 봄" else "닫혀 있음" }
}

class Inbox {
    private val handlers = mutableListOf<(String) -> Unit>()

    fun subscribe(handler: (String) -> Unit) {
        handlers += handler
    }

    fun deliver(message: String) = handlers.forEach { it(message) }
}

inline fun register(inbox: Inbox, describe: () -> String, noinline handler: (String) -> Unit): String {
    inbox.subscribe(handler)
    return describe()
}

inline fun registerMarked(inbox: Inbox, log: MutableList<String>, crossinline handler: (String) -> Unit) {
    inbox.subscribe { message ->
        log += "앞"
        handler(message)
        log += "뒤"
    }
}

class Store {
    private val values = mutableMapOf<String, String>()

    var made: Int = 0
        private set

    fun find(key: String): String? {
        require(key.isNotEmpty()) { "열쇠가 비었어요" }
        return values[key]
    }

    fun save(key: String, value: String): String {
        made++
        values[key] = value
        return value
    }

    inline fun getOrMake(key: String, make: () -> String): String = find(key) ?: save(key, make())
}
