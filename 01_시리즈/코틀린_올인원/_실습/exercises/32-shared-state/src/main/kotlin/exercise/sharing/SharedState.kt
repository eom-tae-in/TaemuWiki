// 실습: 공유 상태와 동기화 (노트 32-99_공유_상태와_동기화_복습, 안내 실습_32_공유_상태)
package exercise.sharing

/** 지금 안에 있는 사람 수와, 가장 많았을 때의 사람 수 */
data class Crowd(val now: Int = 0, val most: Int = 0)

/** 1. 드나드는 사람을 센다. 여러 스레드가 함께 불러도 now와 most가 서로 맞는다. 자물쇠는 쓰지 않는다 */
class Gate {
    fun enter(): Unit = TODO("1번 문제")

    fun leave(): Unit = TODO("1번 문제")

    fun crowd(): Crowd = TODO("1번 문제")
}

/** 2. 이 목록을 한 번에 limit개까지만 바꾼다. 결과의 차례는 목록과 같고, 하나가 실패하면 모두 멈춘다 */
suspend fun <T, R> List<T>.mapAtMost(limit: Int, transform: suspend (T) -> R): List<R> = TODO("2번 문제")

/** 3. 출입증. 만료됐으면 새로 받는다. 여럿이 함께 불러도 새로 받는 일은 한 번만 한다 */
class PassHolder(private val isExpired: (String) -> Boolean, private val issue: suspend () -> String) {
    suspend fun pass(): String = TODO("3번 문제")
}

class Purse(val id: Int, var coins: Int)

/**
 * 4. 지갑끼리 동전을 옮긴다. 모자라면 false. 서로 다른 지갑 사이의 일은 함께 할 수 있고, 서로 주고받아도 멈추지 않는다.
 *
 * 옮기기 전에 approve로 허락을 받는다. 허락을 기다리는 동안에도 두 지갑의 동전은 바뀌지 않는다.
 */
class Bank(purses: List<Purse>, private val approve: suspend () -> Unit) {
    suspend fun move(from: Purse, to: Purse, coins: Int): Boolean = TODO("4번 문제")
}

/**
 * 5. 물건을 불러와 기억한다. 같은 열쇠를 여럿이 함께 찾으면 한 번만 불러오고, 다른 열쇠끼리는 기다리지 않는다.
 *
 * 불러오다 실패하면 기억하지 않는다. 기다리던 다음 사람이 다시 불러온다.
 */
class Shelf<K, V : Any>(private val load: suspend (K) -> V) {
    suspend fun get(key: K): V = TODO("5번 문제")
}
