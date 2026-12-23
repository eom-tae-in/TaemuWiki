// 노트: 17-99_inline_함수_복습
package core.inlining

// region quiz-return
inline fun <T> each(items: List<T>, action: (T) -> Unit) {
    for (item in items) action(item)
}

fun quizReturn(numbers: List<Int>): String {
    each(numbers) { number ->
        if (number == 1) return@each
        if (number == 3) return "셋에서 나감"
    }
    return "끝까지 감"
}
// endregion

// region quiz-order
fun quizOrder(): List<String> {
    val log = mutableListOf<String>()
    val later = task(log) { log += "몸" }
    logged(log, "바깥") { later.run() }
    return log
}
// endregion

// region ledger
class Ledger(balance: Int) {
    var balance = balance
        private set

    fun withdraw(amount: Int) {
        check(amount <= balance) { "잔액이 모자라요" }
        balance -= amount
    }

    fun restore(saved: Int) {
        balance = saved
    }

    inline fun <T> transaction(block: Ledger.() -> T): T? {
        val saved = balance
        var done = false
        try {
            val result = block()
            done = true
            return result
        } catch (_: IllegalStateException) {
            return null
        } finally {
            if (!done) restore(saved)
        }
    }
}

fun payAll(ledger: Ledger, prices: List<Int>): String {
    val paid = ledger.transaction {
        for (price in prices) {
            if (price == 0) return "0원짜리가 있어 그만둠"
            withdraw(price)
        }
        prices.size
    }
    return if (paid == null) "모두 취소" else "$paid 건 결제"
}
// endregion
