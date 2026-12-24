// region database
import java.sql.DriverManager

fun saveToDatabase(totals: Map<String, Int>): Int =
    DriverManager.getConnection("jdbc:h2:mem:ledger").use { connection ->
        connection.createStatement().execute("create table daily(sale_day varchar(5), total int)")
        connection.prepareStatement("insert into daily values (?, ?)").use { insert ->
            totals.forEach { (day, total) ->
                insert.setString(1, day)
                insert.setInt(2, total)
                insert.addBatch()
            }
            insert.executeBatch().sum()
        }
    }
// endregion
