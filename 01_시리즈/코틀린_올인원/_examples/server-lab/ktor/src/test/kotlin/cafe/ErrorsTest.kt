package cafe

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class ErrorsTest {
    // region leak
    @Test
    fun withoutStatusPagesTheMessageLeaks() {
        val server = embeddedServer(Netty, port = 0) {
            routing { get("/pay") { error("card-db:5432에 연결하지 못했어요") } }
        }.start()
        val address = runBlocking { server.engine.resolvedConnectors().single() }

        val answer = ask("http://127.0.0.1:${address.port}/pay")
        assertEquals(500 to "card-db:5432에 연결하지 못했어요", answer)
        server.stop()
    }
    // endregion

    private fun ask(address: String): Pair<Int, String> {
        val request = HttpRequest.newBuilder(URI(address)).build()
        return HttpClient.newHttpClient().send(request, BodyHandlers.ofString()).let { it.statusCode() to it.body() }
    }

    @Test
    fun withStatusPagesOnlyTheStatusIsShown() = testApplication {
        application {
            answerErrors()
            routing { get("/pay") { error("card-db:5432에 연결하지 못했어요") } }
        }
        val answer = client.get("/pay")
        assertEquals(HttpStatusCode.InternalServerError, answer.status)
        assertEquals("Internal Server Error", answer.bodyAsText())
    }

    // region debug
    @Test
    fun theTestServerShowsTheStackTrace() = testApplication {
        routing { get("/pay") { error("연결하지 못했어요") } }

        val answer = client.get("/pay")
        assertEquals(HttpStatusCode.InternalServerError, answer.status)
        assertContains(answer.bodyAsText(), "IllegalStateException: 연결하지 못했어요")
    }
    // endregion
}
