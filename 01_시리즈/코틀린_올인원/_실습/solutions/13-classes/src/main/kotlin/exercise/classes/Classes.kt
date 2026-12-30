// 정답: 클래스와 객체 (해설 해설_13_클래스와_객체)
package exercise.classes

class Wallet(initial: Int) {
    var balance: Int = initial
        private set

    init {
        require(initial >= 0) { "처음 금액은 0 이상이어야 해요: $initial" }
    }

    fun charge(amount: Int) {
        require(amount > 0) { "충전 금액은 0보다 커야 해요: $amount" }
        balance += amount
    }

    fun pay(amount: Int): Boolean {
        require(amount > 0) { "낼 금액은 0보다 커야 해요: $amount" }
        if (amount > balance) return false
        balance -= amount
        return true
    }
}

open class Page(title: String = "제목 없음") {
    val header: String = "== $title =="
}

class ProfilePage(name: String) : Page("$name 님")

@ConsistentCopyVisibility
data class Range private constructor(val start: Int, val end: Int) {
    companion object {
        fun of(start: Int, end: Int): Range? = if (start <= end) Range(start, end) else null
    }
}

enum class CupSize(val code: String, val extra: Int) {
    SMALL("S", 0), MEDIUM("M", 500), LARGE("L", 1_000);

    companion object {
        fun fromCode(code: String): CupSize? = entries.find { it.code == code }
    }
}

sealed interface Delivery {
    data object Ready : Delivery
    data class Shipping(val courier: String, val minutesLeft: Int) : Delivery
    data class Done(val place: String) : Delivery
}

fun describe(delivery: Delivery): String = when (delivery) {
    Delivery.Ready -> "준비 중"
    is Delivery.Shipping if delivery.minutesLeft <= 5 -> "${delivery.courier}, 곧 도착"
    is Delivery.Shipping -> "${delivery.courier}, ${delivery.minutesLeft}분 남음"
    is Delivery.Done -> "${delivery.place}에 도착"
}

@JvmInline
value class Meters(val value: Int) {
    init {
        require(value >= 0) { "거리는 0 이상이어야 해요: $value" }
    }

    override fun toString(): String = "${value}m"
}

@JvmInline
value class Seconds(val value: Int) {
    init {
        require(value >= 0) { "시간은 0 이상이어야 해요: $value" }
    }

    override fun toString(): String = "${value}s"
}

fun metersPerSecond(distance: Meters, time: Seconds): Int? =
    if (time.value == 0) null else distance.value / time.value

interface Clock {
    fun nowMinutes(): Int
}

class Session(private val clock: Clock, private val limit: Int) {
    private var lastUsed = clock.nowMinutes()

    fun touch() {
        lastUsed = clock.nowMinutes()
    }

    fun isExpired(): Boolean = clock.nowMinutes() - lastUsed >= limit
}
