import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json

// region shop
class MenuShop(
    private val api: MenuApi,
    private val cache: MenuCache,
    private val clock: Clock,
) {
    suspend fun menus(): List<Menu> =
        loadOrSaved().filter { it.until > clock.now() }

    private suspend fun loadOrSaved(): List<Menu> = try {
        api.load().also { cache.write(Json.encodeToString(it)) }
    } catch (failure: MenuUnavailable) {
        val saved = cache.read() ?: throw failure
        Json.decodeFromString(saved)
    }
}
// endregion

// region label
fun Menu.label(zone: TimeZone): String {
    val end = until.toLocalDateTime(zone)
    return "$name · ${price}원 · ${end.hour}시까지"
}
// endregion
