// 노트: 36-02_kotlinx.serialization_기초
package ser

import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText

// region file
fun saveOrders(file: Path, orders: List<Order>) = file.writeText(Json.encodeToString(orders))

fun loadOrders(file: Path): List<Order> = Json.decodeFromString(file.readText())
// endregion
