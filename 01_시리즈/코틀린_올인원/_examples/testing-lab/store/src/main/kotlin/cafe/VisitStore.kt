// 노트: 49-06. 방문 기록을 진짜 데이터베이스에 담는 저장소.
package cafe

import java.sql.Connection
import java.sql.Timestamp
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

// region store
interface VisitStore {
    fun lastVisit(name: String): Instant?

    fun record(name: String, at: Instant)
}
// endregion

// region jdbc
open class JdbcVisitStore(private val db: Connection) : VisitStore {
    override fun lastVisit(name: String): Instant? =
        db.prepareStatement("SELECT visited_at FROM visits WHERE name = ?").use { query ->
            query.setString(1, name)
            val rows = query.executeQuery()
            if (rows.next()) rows.getTimestamp(1).toInstant().toKotlinInstant() else null
        }

    override fun record(name: String, at: Instant) = write("MERGE INTO visits (name, visited_at) KEY (name) VALUES (?, ?)", name, at)

    protected fun write(sql: String, name: String, at: Instant) {
        db.prepareStatement(sql).use { command ->
            command.setString(1, name)
            command.setTimestamp(2, Timestamp.from(at.toJavaInstant()))
            command.executeUpdate()
        }
    }
}
// endregion

const val CREATE_VISITS = "CREATE TABLE visits (name VARCHAR(50) PRIMARY KEY, visited_at TIMESTAMP(9) WITH TIME ZONE NOT NULL)"
