// 코틀린의 객체지향: 캡슐화, 다형성, 상속과 합성 (노트 20-01_코틀린의_객체지향)
package core.paradigms

// region encapsulation
class SeatMap(private val total: Int) {
    private val taken = mutableSetOf<Int>()

    val left: Int get() = total - taken.size

    fun reserve(seat: Int): Boolean {
        require(seat in 1..total) { "1번부터 ${total}번까지예요: $seat" }
        return taken.add(seat)
    }

    fun takenSeats(): List<Int> = taken.sorted()
}
// endregion

// region polymorphism
interface PricePolicy {
    fun apply(price: Int): Int
}

object RegularPrice : PricePolicy {
    override fun apply(price: Int): Int = price
}

class PercentOff(private val percent: Int) : PricePolicy {
    override fun apply(price: Int): Int = price - price * percent / 100
}

class Ticket(private val price: Int, private val policy: PricePolicy) {
    fun pay(): Int = policy.apply(price)
}
// endregion

// region composition
fun interface Sender {
    fun send(text: String): Boolean
}

class Retrying(private val inner: Sender, private val times: Int) : Sender {
    override fun send(text: String): Boolean = (1..times).any { inner.send(text) }
}

class Logging(private val inner: Sender, private val log: MutableList<String>) : Sender {
    override fun send(text: String): Boolean {
        val sent = inner.send(text)
        log += if (sent) "보냄: $text" else "실패: $text"
        return sent
    }
}
// endregion

// region wrap-order
class FlakySender(private var failures: Int) : Sender {
    override fun send(text: String): Boolean = failures-- <= 0
}

fun logOutside(log: MutableList<String>): Boolean = Logging(Retrying(FlakySender(2), 3), log).send("안녕")

fun logInside(log: MutableList<String>): Boolean = Retrying(Logging(FlakySender(2), log), 3).send("안녕")
// endregion

// region open-by-design
abstract class Report {
    fun print(): String = "[${title()}] ${body()}"

    protected abstract fun title(): String

    protected open fun body(): String = "내용 없음"
}

class SalesReport(private val total: Int) : Report() {
    override fun title(): String = "매출"

    override fun body(): String = "합계 $total"
}
// endregion
