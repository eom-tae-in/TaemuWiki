// 실습: 클래스와 객체 (노트 13-99_클래스와_객체_복습, 안내 실습_13_클래스와_객체)
package exercise.classes

/**
 * 1. 지갑. initial이 음수면 만들어지지 않는다(IllegalArgumentException).
 * balance는 밖에서 읽기만 된다. charge는 0보다 큰 금액만 받는다(아니면 IllegalArgumentException).
 * pay는 잔액이 모자라면 아무것도 바꾸지 않고 false를 돌려준다.
 */
class Wallet(initial: Int) {
    val balance: Int get() = TODO("1번 문제")
    fun charge(amount: Int): Unit = TODO("1번 문제")
    fun pay(amount: Int): Boolean = TODO("1번 문제")
}

/** 2. 버그 고치기. ProfilePage("다온").header가 "== 다온 님 =="이 되게 한다. 두 클래스를 모두 고쳐도 된다 */
open class Page {
    val header: String = "== ${title()} =="
    open fun title(): String = "제목 없음"
}

class ProfilePage(name: String) : Page() {
    private val text = "$name 님"
    override fun title(): String = text
}

/** 3. start가 end보다 크면 of가 null을 돌려준다. of 말고는 밖에서 만들 길이 없게 한다(copy 포함) */
data class Range(val start: Int, val end: Int) {
    companion object {
        fun of(start: Int, end: Int): Range? = TODO("3번 문제")
    }
}

/** 4. 코드는 S, M, L이고 더 받는 값은 0, 500, 1000원이다. fromCode는 모르는 코드에 null을 돌려준다 */
enum class CupSize {
    SMALL, MEDIUM, LARGE;

    val code: String get() = TODO("4번 문제")
    val extra: Int get() = TODO("4번 문제")

    companion object {
        fun fromCode(code: String): CupSize? = TODO("4번 문제")
    }
}

sealed interface Delivery {
    data object Ready : Delivery
    data class Shipping(val courier: String, val minutesLeft: Int) : Delivery
    data class Done(val place: String) : Delivery
}

/** 5. "준비 중", "한빛택배, 20분 남음", 5분 이하면 "한빛택배, 곧 도착", "문 앞에 도착". else를 쓰지 않는다 */
fun describe(delivery: Delivery): String = TODO("5번 문제")

/** 6. 음수는 만들 수 없다(IllegalArgumentException). 출력은 "100m", "8s" */
@JvmInline
value class Meters(val value: Int)

@JvmInline
value class Seconds(val value: Int)

/** 6. 1초에 몇 미터인지, 나머지는 버린다. 시간이 0이면 null */
fun metersPerSecond(distance: Meters, time: Seconds): Int? = TODO("6번 문제")

interface Clock {
    fun nowMinutes(): Int
}

/** 7. 만든 때나 마지막 touch부터 limit분이 지나면 끝난 것으로 본다(딱 limit분이면 끝남). 시각은 clock에게만 묻는다 */
class Session(private val clock: Clock, private val limit: Int) {
    fun touch(): Unit = TODO("7번 문제")
    fun isExpired(): Boolean = TODO("7번 문제")
}
