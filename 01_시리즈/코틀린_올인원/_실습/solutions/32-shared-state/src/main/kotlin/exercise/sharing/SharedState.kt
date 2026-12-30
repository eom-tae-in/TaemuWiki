// 정답: 공유 상태와 동기화 (안내 실습_32_공유_상태, 해설 해설_32_공유_상태)
@file:OptIn(ExperimentalAtomicApi::class)

package exercise.sharing

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update

/** 지금 안에 있는 사람 수와, 가장 많았을 때의 사람 수 */
data class Crowd(val now: Int = 0, val most: Int = 0)

/** 1. 드나드는 사람을 센다. 여러 스레드가 함께 불러도 now와 most가 서로 맞는다. 자물쇠는 쓰지 않는다 */
class Gate {
    private val crowd = AtomicReference(Crowd())

    fun enter(): Unit = crowd.update { Crowd(it.now + 1, maxOf(it.most, it.now + 1)) }

    fun leave(): Unit = crowd.update { it.copy(now = it.now - 1) }

    fun crowd(): Crowd = crowd.load()
}

/** 2. 이 목록을 한 번에 limit개까지만 바꾼다. 결과의 차례는 목록과 같고, 하나가 실패하면 모두 멈춘다 */
suspend fun <T, R> List<T>.mapAtMost(limit: Int, transform: suspend (T) -> R): List<R> = coroutineScope {
    val permits = Semaphore(limit)
    map { item -> async { permits.withPermit { transform(item) } } }.awaitAll()
}

/** 3. 출입증. 만료됐으면 새로 받는다. 여럿이 함께 불러도 새로 받는 일은 한 번만 한다 */
class PassHolder(private val isExpired: (String) -> Boolean, private val issue: suspend () -> String) {
    private val mutex = Mutex()
    private var current: String? = null

    suspend fun pass(): String = mutex.withLock {
        current?.takeUnless(isExpired) ?: issue().also { current = it }
    }
}

class Purse(val id: Int, var coins: Int)

/**
 * 4. 지갑끼리 동전을 옮긴다. 모자라면 false. 서로 다른 지갑 사이의 일은 함께 할 수 있고, 서로 주고받아도 멈추지 않는다.
 *
 * 옮기기 전에 approve로 허락을 받는다. 허락을 기다리는 동안에도 두 지갑의 동전은 바뀌지 않는다.
 */
class Bank(purses: List<Purse>, private val approve: suspend () -> Unit) {
    private val locks = purses.associate { it.id to Mutex() }

    suspend fun move(from: Purse, to: Purse, coins: Int): Boolean {
        val (first, second) = listOf(from.id, to.id).sorted().map(locks::getValue)
        return first.withLock {
            second.withLock {
                if (from.coins < coins) return false
                approve()
                from.coins -= coins
                to.coins += coins
                true
            }
        }
    }
}

/**
 * 5. 물건을 불러와 기억한다. 같은 열쇠를 여럿이 함께 찾으면 한 번만 불러오고, 다른 열쇠끼리는 기다리지 않는다.
 *
 * 불러오다 실패하면 기억하지 않는다. 기다리던 다음 사람이 다시 불러온다.
 */
class Shelf<K, V : Any>(private val load: suspend (K) -> V) {
    private class Slot<V : Any> {
        val mutex = Mutex()
        var value: V? = null
    }

    private val mutex = Mutex()
    private val slots = mutableMapOf<K, Slot<V>>()

    suspend fun get(key: K): V {
        val slot = mutex.withLock { slots.getOrPut(key) { Slot() } }
        return slot.mutex.withLock { slot.value ?: load(key).also { slot.value = it } }
    }
}
