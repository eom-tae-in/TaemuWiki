package cafe

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class BeanShopTest {
    // region mock
    private val jsonHeader =
        headersOf(HttpHeaders.ContentType, "application/json")

    private fun MockRequestHandleScope.json(body: String): HttpResponseData =
        respond(body, headers = jsonHeader)

    private fun shop(engine: MockEngine): BeanShop =
        BeanShop(HttpClient(engine) { beanShop("http://beans.test") })

    @Test
    fun unknownKeysAreIgnored() = runTest {
        val engine = MockEngine {
            json("""{"name":"예가체프","price":9000,"farm":"코체레"}""")
        }

        assertEquals(Bean("예가체프", 9000), shop(engine).find("예가체프"))
        val asked = engine.requestHistory.single().url
        assertEquals(listOf("beans", "예가체프"), asked.segments)
    }
    // endregion

    @Test
    fun missingBeanIsNull() = runTest {
        assertNull(shop(MockEngine { respondError(HttpStatusCode.NotFound) }).find("없음"))
    }

    // region retry
    @Test
    fun serverErrorsAreRetried() = runTest {
        var asked = 0
        val engine = MockEngine {
            asked += 1
            if (asked < 3) respondError(HttpStatusCode.ServiceUnavailable)
            else json("""{"name":"만델링","price":8000}""")
        }

        assertEquals(8000, shop(engine).find("만델링")?.price)
        assertEquals(3, asked)
    }
    // endregion

    @Test
    fun threeFailuresAreTheEnd() = runTest {
        val engine = MockEngine { respondError(HttpStatusCode.InternalServerError) }
        val failure = assertFailsWith<ServerResponseException> { shop(engine).find("만델링") }
        assertEquals(HttpStatusCode.InternalServerError, failure.response.status)
        assertEquals(3, engine.requestHistory.size)
    }

    @Test
    fun silentServerTimesOut() = runTest {
        assertFailsWith<HttpRequestTimeoutException> { shop(MockEngine { awaitCancellation() }).find("만델링") }
    }

    @Test
    fun withoutExpectSuccessErrorsLookLikeAnswers() = runTest {
        val plain = HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) })
        assertEquals(HttpStatusCode.NotFound, plain.get("http://beans.test/beans").status)
    }

    // region order
    private val silent = MockEngine { awaitCancellation() }

    private fun impatient(retryFirst: Boolean) = HttpClient(silent) {
        val limit = { install(HttpTimeout) { requestTimeoutMillis = 200 } }
        if (!retryFirst) limit()
        install(HttpRequestRetry) {
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            constantDelay(millis = 10, randomizationMs = 0)
        }
        if (retryFirst) limit()
    }
    // endregion

    @Test
    fun installOrderDecidesWhatTheLimitCovers() = runBlocking {
        suspend fun spent(retryFirst: Boolean) = measureTime {
            assertFailsWith<HttpRequestTimeoutException> { impatient(retryFirst).get("http://beans.test") }
        }
        assertTrue(spent(retryFirst = true) >= 600.milliseconds)
        assertTrue(spent(retryFirst = false) < 500.milliseconds)
    }
}
