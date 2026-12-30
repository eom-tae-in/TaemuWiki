package conc.sharing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ObsoleteCoroutinesApi
import kotlinx.coroutines.channels.actor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTime

@OptIn(ExperimentalAtomicApi::class)
class SharingJvmTest {
    @Test
    fun javaSeesSameAtomic() {
        assertEquals("11, 같은 객체: true", shareWithJava())
        assertEquals(listOf("계산: 10", "계산: 50", "결과: 49"), transformRunsTwice())
        assertEquals(400_000L, countWithAdder(4, 100_000))
    }

    @Test
    fun plainListBreaks() = runBlocking {
        repeat(5) {
            val outcome = runCatching {
                val names = mutableListOf<Int>()
                crowd(Dispatchers.Default) { names += 1 }
                names.size
            }
            println("목록: ${outcome.getOrElse { it::class.simpleName }}")
        }
    }

    @Test
    fun printMeasurements() = runBlocking {
        println("그냥 세기: ${List(5) { countPlainly(Dispatchers.Default) }}")
        val counters = mapOf<String, suspend () -> Int>(
            "원자적" to { countAtomically(Dispatchers.Default) },
            "하나씩 가두기" to { countConfined(Dispatchers.Default) },
            "통째로 가두기" to { countConfinedAtOnce(Dispatchers.Default) },
            "따로 세기" to { countSeparately(Dispatchers.Default) },
            "Mutex" to { countWithMutex() },
        )
        repeat(3) { for (count in counters.values) assertEquals(100_000, count()) }
        for ((name, count) in counters) println("$name: ${List(5) { measureTime { val _ = count() }.inWholeMicroseconds }}us")
    }

    @Test
    fun updateLambdaMaySuspend() = runBlocking {
        val seats = AtomicInt(10)
        seats.update { delay(1); it - 1 }
        assertEquals(9, seats.load())
    }

    @Test
    fun actorBuilderIsObsoleteButWorks() = runBlocking {
        val answers = mutableListOf<Int>()
        @OptIn(ObsoleteCoroutinesApi::class)
        val doubler = actor<Int> { for (number in this) answers += number * 2 }
        doubler.send(1); doubler.send(2)
        doubler.close()
        (doubler as kotlinx.coroutines.Job).join()
        assertEquals(listOf(2, 4), answers)
    }

    private suspend fun countWithMutex(): Int {
        val mutex = Mutex()
        var visitors = 0
        crowd(Dispatchers.Default) { mutex.withLock { visitors++ } }
        return visitors
    }

    @Test
    fun oneCoroutineVisitsManyThreads() = runBlocking {
        val names = mutableSetOf<String>()
        withContext(Dispatchers.Default) {
            repeat(4) { launch { repeat(1000) { yield() } } }
            repeat(1000) { names += Thread.currentThread().name.substringBefore(" @"); yield() }
        }
        println("한 코루틴이 지나간 스레드: ${names.size}")
        assertTrue(names.isNotEmpty())
    }
}
