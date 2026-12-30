package cafe

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode.Companion.NotFound
import io.ktor.http.appendPathSegments
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// region config
fun HttpClientConfig<*>.beanShop(address: String) {
    expectSuccess = true   // 200번대가 아니면 예외
    defaultRequest { url(address) }
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    install(HttpRequestRetry) {   // HttpTimeout보다 먼저
        retryOnServerErrors(maxRetries = 2)
        exponentialDelay()
    }
    install(HttpTimeout) { requestTimeoutMillis = 2_000 }
}
// endregion

// region shop
@Serializable
data class Bean(val name: String, val price: Int)

class BeanShop(private val client: HttpClient) {
    suspend fun find(name: String): Bean? = try {
        client.get { url { appendPathSegments("beans", name) } }.body<Bean>()
    } catch (missing: ClientRequestException) {
        if (missing.response.status == NotFound) null else throw missing
    }
}
// endregion
