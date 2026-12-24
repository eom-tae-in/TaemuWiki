package cafe

import org.junit.jupiter.api.Tag
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertTrue

// region postgres
@Tag("container")
@Testcontainers(disabledWithoutDocker = true)
class PostgresTest {
    @Test
    fun realServerAnswers() {
        DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { db ->
            assertTrue(db.isValid(1))
        }
    }

    companion object {
        @Container
        private val postgres = PostgreSQLContainer("postgres:18")
    }
}
// endregion
