package bus

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.appendPathSegments
import io.ktor.http.takeFrom
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 서버가 보내는 버스 한 대. minutes는 지금부터 몇 분 뒤인지다 */
@Serializable
data class Coming(val bus: String, val minutes: Int)

class BusUnavailable(cause: Throwable) : Exception("버스 정보를 받지 못했어요", cause)

// region api
class BusApi(engine: HttpClientEngine, private val server: String) {
    private val client = HttpClient(engine) { expectSuccess = true }
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(stop: String): List<Coming> = try {
        val answer = client.get {
            url {
                takeFrom(server)
                appendPathSegments(listOf("stops", stop), encodeSlash = true)
            }
        }
        json.decodeFromString(answer.bodyAsText())
    } catch (stopped: CancellationException) {
        throw stopped
    } catch (failure: Throwable) {
        throw BusUnavailable(failure)
    }
}
// endregion
