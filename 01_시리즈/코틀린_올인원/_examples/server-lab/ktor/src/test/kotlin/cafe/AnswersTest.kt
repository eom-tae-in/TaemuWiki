package cafe

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class AnswersTest {
    // region type
    @Test
    fun theTypeWeSayDecidesTheAnswer() = testApplication {
        install(ContentNegotiation) { json() }
        routing { pickupRoutes() }

        val narrow = client.get("/pickup/narrow").bodyAsText()
        val wide = client.get("/pickup/wide").bodyAsText()

        assertEquals("""{"shelf":3}""", narrow)
        assertEquals("""{"type":"ready","shelf":3}""", wide)
    }
    // endregion

    @Test
    fun anAnswerWeCannotWriteIsOurFault() = testApplication {
        install(ContentNegotiation) { json() }
        routing { get("/secret") { call.respond(Any()) } }
        assertEquals(500, client.get("/secret").status.value)
    }
}
