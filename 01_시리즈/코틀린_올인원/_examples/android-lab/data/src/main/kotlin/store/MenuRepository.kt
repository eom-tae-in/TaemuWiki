package store

import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Menu(val name: String, val price: Int)

/** 가게 서버. 닿지 않으면 IOException을 던진다. */
fun interface MenuApi {
    suspend fun menus(): List<Menu>
}

// region repository
class MenuRepository(private val api: MenuApi, private val dao: MenuDao) {
    val menus: Flow<List<Menu>> =
        dao.all().map { rows -> rows.map { Menu(it.name, it.price) } }

    /** 서버의 목록을 내려받아 저장해요. 못 받으면 false */
    suspend fun refresh(): Boolean =
        try {
            dao.put(api.menus().map { MenuRow(it.name, it.price) })
            true
        } catch (offline: IOException) {
            false
        }
}
// endregion
