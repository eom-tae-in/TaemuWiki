package cafe

import io.r2dbc.spi.ConnectionFactories
import io.r2dbc.spi.ConnectionFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.r2dbc.connection.R2dbcTransactionManager
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.r2dbc.core.await
import org.springframework.r2dbc.core.awaitSingle
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.annotation.Transactional

// region service
@Service
class Ledger(private val client: DatabaseClient) {
    @Transactional
    suspend fun writeThenFail(menu: String) {
        client.sql("insert into ledger values (:menu)")
            .bind("menu", menu)
            .await()
        delay(5)   // 다른 스레드로 옮겨 갈 수 있다
        error("문제가 생겼어요")
    }

    suspend fun count(): Long =
        client.sql("select count(*) from ledger")
            .map { row -> row.get(0) as Long }
            .awaitSingle()
}
// endregion

@Configuration
@EnableTransactionManagement
class LedgerConfig {
    @Bean
    fun connectionFactory(): ConnectionFactory = ConnectionFactories.get("r2dbc:h2:mem:///ledger;DB_CLOSE_DELAY=-1")

    @Bean
    fun transactionManager(factory: ConnectionFactory) = R2dbcTransactionManager(factory)

    @Bean
    fun client(factory: ConnectionFactory): DatabaseClient = DatabaseClient.create(factory)
}

class SpringReactiveTest {
    // region rollback
    @Test
    fun theAnnotationWorksWithAReactiveManager(): Unit = runBlocking {
        AnnotationConfigApplicationContext(LedgerConfig::class.java, Ledger::class.java).use { context ->
            context.getBean(DatabaseClient::class.java).sql("create table ledger(menu varchar(50))").await()
            val ledger = context.getBean(Ledger::class.java)

            assertFailsWith<IllegalStateException> { ledger.writeThenFail("라테") }
            assertEquals(0, ledger.count())
        }
    }
    // endregion
}
