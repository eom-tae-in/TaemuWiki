// 자원 관리와 use (노트 19-04_자원_관리와_use)
package core.failures

// region resource
class Faucet(private val name: String, private val log: MutableList<String>) : AutoCloseable {
    init {
        log += "$name 열기"
    }

    fun pour(cups: Int): Int {
        if (cups > 3) throw IllegalArgumentException("$name: 너무 많아요")
        log += "$name $cups 잔"
        return cups
    }

    override fun close() {
        log += "$name 닫기"
    }
}
// endregion

// region smallest
fun fill(cups: Int, log: MutableList<String>): Int =
    Faucet("찬물", log).use { faucet -> faucet.pour(cups) }
// endregion

// region by-hand
fun fillByHand(cups: Int, log: MutableList<String>): Int {
    val faucet = Faucet("찬물", log)
    try {
        return faucet.pour(cups)
    } finally {
        faucet.close()
    }
}
// endregion

// region two
fun mix(log: MutableList<String>): Int =
    Faucet("찬물", log).use { cold ->
        Faucet("더운물", log).use { hot ->
            cold.pour(1) + hot.pour(2)
        }
    }
// endregion

// region suppressed
class BrokenFaucet : AutoCloseable {
    override fun close(): Unit = throw IllegalStateException("안 닫혀요")
}

fun bothFail(): Throwable? = runCatching {
    BrokenFaucet().use { throw IllegalArgumentException("물이 안 나와요") }
}.exceptionOrNull()
// endregion

// region leaking
class LineSource(private val lines: List<String>) : AutoCloseable {
    private var closed = false

    fun lines(): Sequence<String> = lines.asSequence().onEach { check(!closed) { "이미 닫혔어요" } }

    override fun close() {
        closed = true
    }
}

fun lazyLines(): Sequence<String> = LineSource(listOf("가", "나")).use { it.lines() }

fun readyLines(): List<String> = LineSource(listOf("가", "나")).use { it.lines().toList() }
// endregion

// region from-lambda
fun borrowed(log: MutableList<String>): AutoCloseable {
    log += "빌림"
    return AutoCloseable { log += "돌려줌" }
}
// endregion
