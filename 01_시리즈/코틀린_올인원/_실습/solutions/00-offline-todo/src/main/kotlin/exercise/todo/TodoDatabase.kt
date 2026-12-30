package exercise.todo

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "todo")
data class TodoRow(
    @PrimaryKey val id: String,
    val title: String,
    val done: Boolean = false,
    /** 이 기기에서 고칠 때마다 1씩 늘어요. */
    val version: Int = 1,
    /** 서버에 보낸 마지막 version */
    val sent: Int = 0,
)

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo ORDER BY rowid")
    fun all(): Flow<List<TodoRow>>

    @Insert
    suspend fun add(row: TodoRow)

    @Query("UPDATE todo SET done = NOT done, version = version + 1 WHERE id = :id")
    suspend fun toggle(id: String)

    @Query("SELECT * FROM todo WHERE version > sent ORDER BY rowid")
    suspend fun unsent(): List<TodoRow>

    @Query("UPDATE todo SET sent = :version WHERE id = :id")
    suspend fun markSent(id: String, version: Int)

    @Query(
        """
        INSERT INTO todo (id, title, done, version, sent) VALUES (:id, :title, :done, 1, 1)
        ON CONFLICT (id) DO UPDATE SET title = excluded.title, done = excluded.done
        WHERE version = sent
        """,
    )
    suspend fun take(id: String, title: String, done: Boolean)
}

@Database(entities = [TodoRow::class], version = 1, exportSchema = false)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun todos(): TodoDao
}
