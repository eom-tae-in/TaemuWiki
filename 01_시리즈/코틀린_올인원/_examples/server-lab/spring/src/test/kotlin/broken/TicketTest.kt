package broken

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.hibernate.Hibernate
import org.hibernate.LazyInitializationException
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.ContextConfiguration

@DataJpaTest
@ContextConfiguration(classes = [BrokenApplication::class])
class TicketTest(
    private val tickets: Tickets,
    private val seats: Seats,
    private val entities: TestEntityManager,
    private val database: JdbcClient,
) {
    private fun newTicket() = Ticket("라테", 1, seats.save(Seat("창가")))

    private fun readAgain(id: Long): Ticket {
        entities.flush()
        entities.clear()
        return tickets.findByIdOrNull(id)!!
    }

    // region lost
    @Test
    fun savingLosesTheTicketInASet() {
        val ticket = newTicket()
        val tray = hashSetOf(ticket)

        tickets.save(ticket)   // 번호가 0에서 1로 바뀐다

        assertFalse(ticket in tray)
    }
    // endregion

    // region copy
    @Test
    fun savingACopyChangesTheOriginal() {
        val ticket = tickets.save(newTicket())

        tickets.save(ticket.copy(cups = 9))

        assertEquals(9, ticket.cups)
        assertEquals(1, tickets.count())
    }
    // endregion

    // region lazy
    @Test
    fun printingATicketAsksTheDatabase() {
        val ticket = readAgain(tickets.save(newTicket()).id)
        assertFalse(Hibernate.isInitialized(ticket.seat))
        println(ticket)
        assertTrue(Hibernate.isInitialized(ticket.seat))   // 자리를 읽어 왔다

        val detached = readAgain(ticket.id)
        entities.clear()
        assertFailsWith<LazyInitializationException> { detached.toString() }
    }
    // endregion

    // region init
    @Test
    fun theInitializerDoesNotRunWhenReading() {
        val saved = seats.saveAndFlush(Seat("창가"))
        assertEquals("창가 자리", saved.label)

        entities.clear()
        val read = seats.findByIdOrNull(saved.id)
        assertEquals("창가", read?.name)
        assertNull(read?.label)   // String인데 null이다
    }
    // endregion

    // region null
    @Test
    fun aNullInTheTableSlipsIntoAString() {
        database.sql("insert into ticket(cups) values (1)").update()

        val menu: String = tickets.findAll().single().menu

        assertEquals<String?>(null, menu)
        assertFailsWith<NullPointerException> { menu.length }
    }
    // endregion

    // region returns-test
    @Test
    fun theReturnTypeDecidesWhatMissingMeans() {
        assertNull(tickets.findFirstByMenu("모카"))
        assertFailsWith<EmptyResultDataAccessException> { tickets.getByMenu("모카") }
    }
    // endregion
}
