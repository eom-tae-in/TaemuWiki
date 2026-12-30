import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant
import kotlinx.serialization.Serializable

// region menu
@Serializable
data class Menu(val name: String, val price: Int, val until: Instant)
// endregion

// region api
class MenuUnavailable(cause: Throwable) :
    Exception("메뉴를 받지 못했어요", cause)

class MenuApi(engine: HttpClientEngine, private val server: String) {
    private val client = HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json() }
    }

    suspend fun load(): List<Menu> = try {
        client.get("$server/menus").body()
    } catch (stop: CancellationException) {
        throw stop
    } catch (failure: Throwable) {
        throw MenuUnavailable(failure)
    }
}
// endregion
