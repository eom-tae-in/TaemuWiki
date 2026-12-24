package store

import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

// region entity
@Entity(tableName = "menu")
data class MenuRow(
    @PrimaryKey val name: String,
    val price: Int,
)
// endregion

// region dao
@Dao
interface MenuDao {
    @Query("SELECT * FROM menu ORDER BY name")
    fun all(): Flow<List<MenuRow>>

    @Query("SELECT * FROM menu WHERE price <= :limit ORDER BY price")
    suspend fun upTo(limit: Int): List<MenuRow>

    @Upsert
    suspend fun put(menus: List<MenuRow>)
}
// endregion

// region database
@Database(entities = [MenuRow::class], version = 1)
abstract class MenuDatabase : RoomDatabase() {
    abstract fun menus(): MenuDao
}
// endregion
