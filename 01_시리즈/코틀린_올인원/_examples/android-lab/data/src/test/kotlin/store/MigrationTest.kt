package store

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

// 노트: 59-12. 앱을 새 판으로 올린 뒤 옛 파일을 여는 상황
// region next
@Entity(tableName = "menu")
data class NextMenuRow(
    @PrimaryKey val name: String,
    val price: Int,
    @ColumnInfo(defaultValue = "0") val soldOut: Boolean = false,
)

@Database(entities = [NextMenuRow::class], version = 2)
abstract class NextMenuDatabase : RoomDatabase() {
    abstract fun menus(): NextMenuDao
}
// endregion

@Dao
interface NextMenuDao {
    @Query("SELECT * FROM menu")
    suspend fun all(): List<NextMenuRow>
}

// region migration
val addSoldOut = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE menu ADD COLUMN soldOut INTEGER NOT NULL DEFAULT 0"
        )
    }
}
// endregion

class MigrationTest {
    private val file = File.createTempFile("menu", ".db").apply { delete() }

    @AfterTest
    fun clean() {
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    private suspend fun saveWithTheOldApp() {
        val db = Room.databaseBuilder<MenuDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .build()
        db.menus().put(listOf(MenuRow("라테", 4500)))
        db.close()
    }

    private fun nextApp() = Room.databaseBuilder<NextMenuDatabase>(name = file.absolutePath)
        .setDriver(BundledSQLiteDriver())

    // region forgot
    @Test
    fun withoutAMigrationTheAppStops() = runTest {
        saveWithTheOldApp()
        val db = nextApp().build()

        val error = assertFailsWith<IllegalStateException> { db.menus().all() }
        println("== ${error.message}")
        db.close()
    }
    // endregion

    // region migrated
    @Test
    fun aMigrationKeepsTheRows() = runTest {
        saveWithTheOldApp()
        val db = nextApp().addMigrations(addSoldOut).build()

        val latte = NextMenuRow("라테", 4500, soldOut = false)
        assertEquals(listOf(latte), db.menus().all())
        db.close()
    }
    // endregion
}
