package cafe

import io.r2dbc.spi.ConnectionFactories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private const val CREATE_NAP = "create alias nap for \"java.lang.Thread.sleep(long)\""

class ReactiveStoreTest {
    private val factory = ConnectionFactories.get("r2dbc:h2:mem:///reactive${System.nanoTime()};DB_CLOSE_DELAY=-1")

    @Test
    fun ordersArriveAsAFlow(): Unit = runBlocking {
        factory.use { connection ->
            connection.run("create table orders(menu varchar(50), cups int, memo varchar(200))")
            connection.run("insert into orders values ('라테', 2, null)")

            assertEquals(listOf(Order("라테", 2, null)), connection.ordersOf("라테").toList())
        }
    }

    // region h2-blocks
    @Test
    fun thisDriverStillBlocksTheThread(): Unit = runBlocking {
        factory.use { it.run(CREATE_NAP) }   // 정한 시간만큼 쉬는 함수

        val taken = measureTime {
            coroutineScope {
                repeat(5) { launch { factory.use { it.run("call nap(200)") } } }
            }
        }
        assertTrue(taken >= 1.seconds)   // 겹쳤다면 0.2초쯤이다
    }
    // endregion
}
