package exercise.cafe

import exercise.cafe.Status.MAKING
import exercise.cafe.Status.READY
import exercise.cafe.Status.WAITING
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest

class DbOrdersTest {
    private val database = openDatabase("jdbc:h2:mem:orders${System.nanoTime()};DB_CLOSE_DELAY=-1")
    private val orders = DbOrders(database)

    @Test
    fun `2 - 넣은 주문을 번호로 찾는다`() = runTest {
        val latte = orders.add(NewOrder("라테", cups = 2))

        assertEquals(Order(latte.id, "라테", 2, WAITING), latte)
        assertEquals(latte, orders.find(latte.id))
        assertNull(orders.find(latte.id + 1))
    }

    @Test
    fun `2 - 상태로 골라 먼저 온 것부터 보여 준다`() = runTest {
        val (latte, mocha, tea) = listOf("라테", "모카", "홍차").map { orders.add(NewOrder(it)) }
        orders.move(latte.id, WAITING, MAKING)

        assertEquals(listOf(mocha, tea), orders.list(WAITING))
        assertEquals(listOf("라테", "모카", "홍차"), orders.list().map { it.menu })
        assertEquals(emptyList(), orders.list(READY))
    }

    @Test
    fun `2 - 상태가 다르면 바꾸지 않는다`() = runTest {
        val latte = orders.add(NewOrder("라테"))

        assertFalse(orders.move(latte.id, from = MAKING, to = READY))
        assertEquals(WAITING, orders.find(latte.id)?.status)
    }

    @Test
    fun `2 - 스무 명이 한꺼번에 집어도 한 명만 맡는다`() = runTest {
        val latte = orders.add(NewOrder("라테"))

        val taken = List(20) { async(Dispatchers.Default) { orders.move(latte.id, WAITING, MAKING) } }.awaitAll()

        assertEquals(1, taken.count { it })
    }

    @Test
    fun `2 - 질의는 넘겨받은 디스패처에서 돈다`() = runTest {
        val dispatched = AtomicInteger()
        val counting = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched.incrementAndGet()
                Dispatchers.IO.dispatch(context, block)
            }
        }
        val watched = DbOrders(database, io = counting)

        watched.add(NewOrder("라테"))
        watched.list()

        assertTrue(dispatched.get() >= 2, "io로 옮긴 횟수: $dispatched")
    }
}
