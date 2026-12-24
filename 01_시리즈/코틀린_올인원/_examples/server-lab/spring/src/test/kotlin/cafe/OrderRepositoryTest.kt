package cafe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient

// region data
@DataJpaTest
class OrderRepositoryTest(
    private val orders: OrderRepository,
    private val entities: TestEntityManager,
    private val database: JdbcClient,
) {
    @Test
    fun aSavedOrderComesBack() {
        orders.saveAndFlush(Order("라테", 2))
        entities.clear()   // 메모리의 것 말고 표에서 읽게 한다

        assertEquals(2, orders.findFirstByMenu("라테")?.cups)
        assertNull(orders.findFirstByMenu("모카"))
    }
// endregion

    // region identity
    @Test
    fun theSameRowIsTheSameOrder() {
        val fresh = Order("라테", 1)
        val tray = hashSetOf(fresh)
        orders.saveAndFlush(fresh)
        assertEquals(true, fresh in tray)

        entities.clear()
        assertEquals(fresh, orders.findFirstByMenu("라테"))
    }
    // endregion

    @Test
    fun theTableRefusesNull() {
        assertFailsWith<DataIntegrityViolationException> {
            database.sql("insert into orders(menu, cups) values (null, 1)").update()
        }
    }
}
