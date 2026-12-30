package cafe

import java.sql.Connection
import java.sql.SQLTransientConnectionException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

const val POOL_SIZE = 4

/** 데이터베이스 안에서 정한 시간만큼 쉰다. 느린 조회 대신 쓴다. */
fun Connection.slowQuery(millis: Int) {
    prepareStatement("call nap(?)").use { statement ->
        statement.setInt(1, millis)
        statement.execute()
    }
}

class OrderStoreTest {
    private val url = "jdbc:h2:mem:store${System.nanoTime()};DB_CLOSE_DELAY=-1"
    private val pool = openPool(url, POOL_SIZE, patience = 300.milliseconds)
    private val database = Database(pool, POOL_SIZE)

    init {
        pool.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("create table orders(menu varchar(50), cups int, memo varchar(200))")
                statement.execute("create alias nap for \"java.lang.Thread.sleep(long)\"")
            }
        }
    }

    @AfterTest
    fun close() = pool.close()

    @Test
    fun ordersComeBack(): Unit = runBlocking {
        database.use { it.add(Order("라테", 2, memo = null)) }

        assertEquals(listOf(Order("라테", 2, null)), database.use { it.ordersOf("라테") })
    }

    // region injection
    private fun Connection.countBadly(menu: String): Int =
        createStatement().use { statement ->
            val sql = "select count(*) from orders where menu = '$menu'"
            statement.executeQuery(sql).use { it.next(); it.getInt(1) }
        }

    @Test
    fun aTemplateLetsTheGuestWriteSql(): Unit = runBlocking {
        database.use { it.add(Order("비밀 메뉴", 1, memo = null)) }
        val trick = "' or '1'='1"

        assertEquals(1, database.use { it.countBadly(trick) })
        assertEquals(0, database.use { it.ordersOf(trick) }.size)
    }
    // endregion

    // region rollback
    @Test
    fun halfAnOrderIsNotKept(): Unit = runBlocking {
        assertFailsWith<IllegalStateException> {
            database.transaction { connection ->
                connection.add(Order("라테", 1, memo = null))
                error("재고가 없어요")
            }
        }
        assertEquals(0, database.use { it.ordersOf("라테") }.size)
    }
    // endregion

    // region impatient
    @Test
    fun tooManyAsksGetNoConnection(): Unit = runBlocking {
        val answers = coroutineScope {
            List(20) {
                async(Dispatchers.IO) {
                    runCatching { pool.connection.use { it.slowQuery(200) } }
                }
            }.awaitAll()
        }
        val refused = answers.mapNotNull { it.exceptionOrNull() }
        assertTrue(refused.isNotEmpty())
        assertTrue(refused.all { it is SQLTransientConnectionException })
    }

    @Test
    fun aLaneMakesThemWaitInstead(): Unit = runBlocking {
        coroutineScope {
            repeat(20) { launch { database.use { it.slowQuery(200) } } }
        }
    }
    // endregion

    // region hungry
    /** 조회 100개를 띄워 둔 채 상관없는 일이 얼마나 기다리는지 잰다. */
    private suspend fun waitOfOtherWork(query: suspend () -> Unit): Duration =
        coroutineScope {
            repeat(100) { launch(Dispatchers.IO) { query() } }
            delay(20.milliseconds)
            measureTime {
                withContext(Dispatchers.IO) { }   // 파일을 읽는 자리라고 하자
            }
        }
    // endregion

    // region hungry-test
    @Test
    fun waitingForConnectionsStarvesOtherWork(): Unit = runBlocking {
        val patient = openPool(url, POOL_SIZE)
        val crowded = waitOfOtherWork {
            patient.connection.use { it.slowQuery(20) }
        }
        val withLane = waitOfOtherWork {
            database.use { it.slowQuery(20) }
        }
        println("함께 쓰면 $crowded, 줄을 따로 두면 $withLane")
        assertTrue(withLane < crowded)
        patient.close()
    }
    // endregion

    // region cancel
    @Test
    fun aRunningQueryIgnoresCancellation(): Unit = runBlocking {
        val taken = measureTime {
            assertFailsWith<TimeoutCancellationException> {
                withTimeout(100.milliseconds) {
                    database.use { it.slowQuery(1000) }
                }
            }
        }
        assertTrue(taken >= 1.seconds)
    }
    // endregion

    // region borrow-twice
    @Test
    fun borrowingTwiceCanBlockEveryone(): Unit = runBlocking {
        val answers = coroutineScope {
            List(POOL_SIZE) {
                async(Dispatchers.IO) {
                    runCatching {
                        pool.connection.use {
                            Thread.sleep(50)              // 모두 하나씩 쥐었다
                            pool.connection.use { }       // 하나 더 빌린다
                        }
                    }
                }
            }.awaitAll()
        }
        assertTrue(answers.any { it.isFailure })
    }
    // endregion
}
