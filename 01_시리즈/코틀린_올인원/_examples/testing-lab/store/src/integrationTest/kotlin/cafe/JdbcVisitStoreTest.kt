package cafe

import org.junit.jupiter.api.AfterEach
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.time.Instant

// region jdbc-test
class JdbcVisitStoreTest : VisitStoreContract() {
    private val db = DriverManager.getConnection("jdbc:h2:mem:").apply {
        createStatement().use { it.execute(CREATE_VISITS) }
    }
    override val store = JdbcVisitStore(db)

    @AfterEach
    fun close() = db.close()
}
// endregion

// region first-try
class FirstTry(db: java.sql.Connection) : JdbcVisitStore(db) {
    override fun record(name: String, at: Instant) = write("INSERT INTO visits (name, visited_at) VALUES (?, ?)", name, at)
}
// endregion

class FirstTryTest {
    @Test
    fun secondVisitBreaksThePlainInsert() {
        DriverManager.getConnection("jdbc:h2:mem:").use { db ->
            db.createStatement().use { it.execute(CREATE_VISITS) }
            val store = FirstTry(db)
            val now = Instant.parse("2026-12-21T09:00:00Z")
            store.record("다온", now)
            val error = assertFailsWith<SQLException> { store.record("다온", now) }
            println(error)
            assertContains(error.message!!, "Unique index or primary key violation")
        }
    }
}
