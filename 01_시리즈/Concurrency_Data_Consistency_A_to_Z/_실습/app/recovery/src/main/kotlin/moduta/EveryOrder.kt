package moduta

/** 34장: 보상 소비자를 작은 모형으로 만들고, 섞이는 순서와 꺼지는 자리를 모두 늘어놓아요. DB도 스레드도 없어요. */
// #region world
/** 지금의 상태. 이 값이 같으면 앞으로 일어날 수 있는 일도 같아요. */
data class World(
    val received: Boolean = false,   // DB: 수신 기록
    val paid: Int = 0,               // DB: 지급한 횟수
    val read: Boolean = false,       // Kafka: 여기까지 읽음
    val a: Int = 0, val b: Int = 0,  // 두 소비자가 몇 번째 줄까지 했나
    val crashes: Int = 0,
)

/** 소비자가 하는 일의 차례. 줄 하나가 한 번에 끝나는 일이에요. */
typealias Line = (World) -> World?   // null이면 "할 것이 없어 끝"
// #endregion

val markRead: Line = { it.copy(read = true) }
val checkThenReceive: Line = { if (it.received) null else it.copy(received = true) }
val check: Line = { if (it.received) null else it }
val receive: Line = { it.copy(received = true) }
val pay: Line = { it.copy(paid = it.paid + 1) }
val together: Line = { if (it.received) null else it.copy(received = true, paid = it.paid + 1) }

val versions = linkedMapOf(
    "받음을 적고, 따로 지급" to listOf("받음 적기" to checkThenReceive, "지급" to pay, "위치 적기" to markRead),
    "확인하고 지급한 뒤, 받음을 적음" to listOf("확인" to check, "지급" to pay, "받음 적기" to receive, "위치 적기" to markRead),
    "위치부터 적음" to listOf("위치 적기" to markRead, "받음과 지급" to together),
    "받음과 지급을 한 트랜잭션에" to listOf("받음과 지급" to together, "위치 적기" to markRead),
)

data class Found(val states: Int, val path: List<String>?)

// #region search
/** 갈 수 있는 모든 상태를 가까운 것부터 다 가 봐요. 틀린 끝을 만나면 길을 돌려줘요. */
fun search(lines: List<Pair<String, Line>>, crashes: Int = 2): Found {
    val path = linkedMapOf(World() to listOf<String>())
    val todo = ArrayDeque(path.keys)
    while (todo.isNotEmpty()) {
        val now = todo.removeFirst()
        val next = moves(now, lines, crashes)
        if (now.paid > 1) return Found(path.size, path[now])         // 두 번 줌
        if (next.isEmpty() && now.paid != 1) return Found(path.size, path[now])
        for ((name, world) in next)
            if (world !in path) {
                path[world] = path[now]!! + name; todo += world
            }
    }
    return Found(path.size, null)                                    // 반례 없음
}
// #endregion

/** 한 걸음으로 갈 수 있는 곳: A나 B가 한 줄 하기, A나 B가 꺼지기(모두 두 번까지). */
fun moves(w: World, lines: List<Pair<String, Line>>, crashes: Int): List<Pair<String, World>> = buildList {
    for (who in listOf("A", "B")) {
        val at = if (who == "A") w.a else w.b
        fun put(x: World, n: Int) = if (who == "A") x.copy(a = n) else x.copy(b = n)
        if (at == 0) { if (!w.read) add("$who 받아 옴" to put(w, 1)); continue }
        val (name, line) = lines[at - 1]
        val done = line(w)
        // 이미 받은 소식이면 남은 일은 위치 적기뿐이에요
        if (done == null) add("$who 이미 받음" to put(w.copy(read = true), 0))
        else add("$who $name" to put(done, if (at == lines.size) 0 else at + 1))
        if (w.crashes < crashes) add("$who 꺼짐" to put(w, 0).copy(crashes = w.crashes + 1))
    }
}

fun main() {
    for ((name, lines) in versions) {
        val (seen, bad) = search(lines)
        println("$name: 상태 ${seen}가지, " + (if (bad == null) "반례 없음" else "반례 ${bad.joinToString(" → ")}"))
        check((bad == null) == (name == versions.keys.last())) { name }
    }
}
