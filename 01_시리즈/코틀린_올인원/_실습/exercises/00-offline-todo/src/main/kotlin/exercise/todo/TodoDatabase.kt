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

/** 1단계. 본문의 TODO를 지우고 @Query를 붙여요. 마지막 함수는 3단계예요. */
@Dao
interface TodoDao {
    @Query("SELECT * FROM todo ORDER BY rowid")
    fun all(): Flow<List<TodoRow>>

    @Insert
    suspend fun add(row: TodoRow)

    /** 끝냄과 안 끝냄을 뒤집고 version을 올려요. */
    suspend fun toggle(id: String): Unit = TODO("1단계")

    /** 아직 안 보낸 변경이 있는 줄 */
    suspend fun unsent(): List<TodoRow> = TODO("1단계")

    /** [version]까지 보냈다고 적어요. */
    suspend fun markSent(id: String, version: Int): Unit = TODO("1단계")

    /** 서버에서 온 것을 넣어요. 안 보낸 변경이 있는 줄은 건드리지 않아요. */
    suspend fun take(id: String, title: String, done: Boolean): Unit = TODO("3단계")
}

@Database(entities = [TodoRow::class], version = 1, exportSchema = false)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun todos(): TodoDao
}
