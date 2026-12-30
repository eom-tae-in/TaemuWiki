package cafe

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

// region types
data class Menu(val name: String, val price: Int)

enum class Size { SMALL, LARGE }

sealed interface Payment {
    class Paid(val won: Int) : Payment
    class Refused(val reason: String) : Payment
}

class SoldOut(menu: String) : Exception("$menu 재료가 없어요")
// endregion

// region shop
class Shop {
    fun priceOf(name: String): Int? = if (name == "라떼") 5_000 else null

    fun total(menu: Menu, size: Size = Size.SMALL): Int =
        if (size == Size.LARGE) menu.price + 500 else menu.price

    @Throws(SoldOut::class)
    fun make(name: String): String =
        if (name == "모카") throw SoldOut(name) else "$name 나왔어요"

    fun pay(won: Int): Payment =
        if (won >= 5_000) Payment.Paid(won) else Payment.Refused("돈이 모자라요")
}
// endregion

// region async
class Counter {
    @Throws(SoldOut::class, CancellationException::class)
    suspend fun brew(name: String): String {
        delay(100)
        return if (name == "모카") throw SoldOut(name) else "$name 나왔어요"
    }

    /** 앞에 남은 사람 수 */
    fun waiting(): Flow<Int> = flow {
        for (people in 2 downTo 0) {
            emit(people)
            delay(50)
        }
    }
}
// endregion

fun greeting(): String = "어서 오세요"

// region refund
/** @Throws가 없다. Swift가 이 예외를 받을 길이 없어 앱이 꺼진다 */
fun refund(won: Int): Int {
    require(won > 0) { "돌려줄 돈이 없어요" }
    return won
}
// endregion

// region roast
/** 다 볶을 때까지 기다린다. 그만두라고 하면 불부터 끈다 */
@Throws(CancellationException::class)
suspend fun roast(): String = try {
    delay(1_000)
    "다 볶았어요"
} finally {
    println("불을 껐어요")
}
// endregion
