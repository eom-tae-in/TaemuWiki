package cafe

import org.jetbrains.exposed.v1.core.SqlLogger
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.expandArgs
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** 테스트마다 빈 데이터베이스를 새로 만든다. */
fun openCafe(): Database {
    val name = "cafe${System.nanoTime()}"
    val database = Database.connect("jdbc:h2:mem:$name;DB_CLOSE_DELAY=-1")
    transaction(database) { SchemaUtils.create(Guests, Orders) }
    return database
}

fun Database.addGuest(guestName: String): Int = transaction(this) {
    Guests.insertAndGetId { it[name] = guestName }.value
}

/** 블록이 데이터베이스에 보낸 SQL을 모은다. */
fun Database.sqlOf(block: () -> Any?): List<String> {
    val sent = mutableListOf<String>()
    transaction(this) {
        addLogger(object : SqlLogger {
            override fun log(context: StatementContext, transaction: Transaction) {
                sent += context.expandArgs(transaction)
            }
        })
        block()
    }
    return sent
}
