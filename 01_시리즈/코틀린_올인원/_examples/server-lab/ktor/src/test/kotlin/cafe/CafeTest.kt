package cafe

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.ContentType.Text
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpStatusCode.Companion.BadRequest
import io.ktor.http.HttpStatusCode.Companion.Created
import io.ktor.http.HttpStatusCode.Companion.UnsupportedMediaType
import io.ktor.http.contentType
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class CafeTest {
    private val json = ContentType.Application.Json

    private suspend fun ApplicationTestBuilder.order(body: String, type: ContentType = json): HttpResponse =
        client.post("/orders") { contentType(type); setBody(body) }

    private suspend fun HttpResponse.answer(): Pair<Int, String> = status.value to bodyAsText()

    @Test
    fun helloAnswers() = testApplication {
        application { hello() }
        assertEquals("어서 오세요", client.get("/hello").bodyAsText())
        assertEquals(HttpStatusCode.NotFound, client.get("/").status)
    }

    // region first
    @Test
    fun aNewOrderGetsANumber() = testApplication {
        application { cafe(MemoryOrders(NewOrder("라테"))) }

        val answer = client.post("/orders") {
            contentType(ContentType.Application.Json)
            setBody("""{"menu":"모카","cups":2}""")
        }

        assertEquals(HttpStatusCode.Created, answer.status)
        assertEquals("""{"id":2,"menu":"모카","cups":2}""", answer.bodyAsText())
    }
    // endregion

    @Test
    fun pathsAreMatchedByShape() = testApplication {
        application { cafe(MemoryOrders(NewOrder("라테"))) }
        assertEquals(200 to """{"id":1,"menu":"라테","cups":1}""", client.get("/orders/1").answer())
        assertEquals(200 to "1건", client.get("/orders/count").answer())
        assertEquals(404 to "9번 주문이 없어요", client.get("/orders/9").answer())
        assertEquals(400 to "For input string: \"abc\"", client.get("/orders/abc").answer())
        assertEquals(405, client.post("/orders/count").status.value)
    }

    // region bodies
    @Test
    fun wrongBodiesGetFourHundreds() = testApplication {
        application { cafe() }

        assertEquals(Created, order("""{"menu":"차"}""").status)
        assertEquals(BadRequest, order("""{"cups":2}""").status)
        assertEquals(BadRequest, order("""{"menu":null}""").status)
        assertEquals(BadRequest, order("""{"menu":"차","sugar":1}""").status)
        assertEquals(BadRequest, order("""{"menu":"차","cups":99}""").status)
        assertEquals(UnsupportedMediaType, order("차", Text.Plain).status)
    }
    // endregion

    @Test
    fun theDefaultFormatIsLenient() = testApplication {
        application { cafe() }
        assertEquals("""{"id":1,"menu":"차","cups":2}""", order("""{menu:차,"cups":"2"}""").bodyAsText())
    }

    @Test
    fun theRuleMessageReachesTheGuest() = testApplication {
        application { cafe() }
        assertEquals(400 to "한 번에 열 잔까지예요", order("""{"menu":"차","cups":99}""").answer())
    }

    @Test
    fun unknownFormatsAreNotAcceptable() = testApplication {
        application { cafe() }
        assertEquals(406, client.get("/orders") { header(HttpHeaders.Accept, "application/xml") }.status.value)
    }

    @Test
    fun aRouteInsideAHandlerAppearsLate() = testApplication {
        routing {
            get("/a") {
                get("/b") { call.respondText("b") }
                call.respondText("a")
            }
        }
        assertEquals(404, client.get("/b").status.value)
        client.get("/a")
        assertEquals("b", client.get("/b").bodyAsText())
        assertEquals(404, client.get("/a/b").status.value)
    }

    @Test
    fun theSecondAnswerIsDropped() = testApplication {
        routing { get("/twice") { call.respondText("첫째"); call.respondText("둘째") } }
        assertEquals("첫째", client.get("/twice").bodyAsText())
    }
}
