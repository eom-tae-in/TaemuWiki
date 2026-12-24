package cafe

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpStatusCode.Companion.InternalServerError
import io.ktor.http.HttpStatusCode.Companion.ServiceUnavailable
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.application.install
import io.ktor.server.application.isHandled
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class PipelineTest {
    // region order
    @Test
    fun phasesRunInOrder() = testApplication {
        val seen = mutableListOf<String>()
        application { phases(seen::add) }
        client.get("/latte")

        assertEquals(
            listOf(
                "Setup", "Monitoring 들어감", "Plugins",
                "Call: 우리 코드", "  보내기 Transform", "Call: 답한 뒤",
                "Fallback", "Monitoring 나옴",
            ),
            seen,
        )
    }
    // endregion

    @Test
    fun anUnknownPathSkipsOnlyOurCode() = testApplication {
        val seen = mutableListOf<String>()
        application { phases(seen::add) }
        assertEquals(HttpStatusCode.NotFound, client.get("/nope").status)
        assertEquals(listOf("Setup", "Monitoring 들어감", "Plugins", "  보내기 Transform", "Fallback", "Monitoring 나옴"), seen)
    }

    @Test
    fun ourOwnPhaseGoesWhereWePutIt() = testApplication {
        val seen = mutableListOf<String>()
        application {
            audit(seen::add)
            assertEquals(listOf("Setup", "Monitoring", "Plugins", "Validators", "Audit", "Call", "Fallback"), phaseNames())
        }
        client.get("/")
        assertEquals(listOf("Audit"), seen)
    }

    @Test
    fun finishSkipsTheRest() = testApplication {
        val seen = mutableListOf<String>()
        application { closedOnMonday { true }; phases(seen::add) }
        assertEquals("월요일은 쉬어요", client.get("/latte").bodyAsText())
        assertEquals(listOf("Setup", "Monitoring 들어감", "  보내기 Transform", "Monitoring 나옴"), seen)
    }

    // region staff
    @Test
    fun strangersStopAtTheDoor() = testApplication {
        var opened = 0
        routing {
            route("/kitchen") {
                install(StaffOnly) { badge = "바리스타" }
                get { opened += 1; call.respondText("주방") }
            }
            get("/hall") { call.respondText("홀") }
        }

        assertEquals(HttpStatusCode.Forbidden, client.get("/kitchen").status)
        assertEquals(0, opened)
        assertEquals("홀", client.get("/hall").bodyAsText())

        val staff = client.get("/kitchen") { header("X-Badge", "바리스타") }
        assertEquals("주방", staff.bodyAsText())
    }
    // endregion

    // region timing
    @Test
    fun timingUsesTheGivenClock() = testApplication {
        val clock = TestTimeSource()
        install(Timing) { this.clock = clock }
        routing {
            get("/slow") {
                clock += 120.milliseconds
                call.respondText("끝")
            }
        }

        val answer = client.get("/slow")
        assertEquals("app;dur=120", answer.headers["Server-Timing"])
    }
    // endregion

    // region mystery
    private val closed = createApplicationPlugin("Closed") {
        onCall { it.respondText("쉬는 날", status = ServiceUnavailable) }
    }

    @Test
    fun timingFirstIsFine() = testApplication {
        install(Timing)
        install(closed)
        assertEquals(ServiceUnavailable, client.get("/").status)
    }

    @Test
    fun timingLastBreaksTheAnswer() = testApplication {
        install(closed)
        install(Timing)
        assertEquals(InternalServerError, client.get("/").status)
    }
    // endregion

    @Test
    fun timingFromSetupMayComeLast() = testApplication {
        install(closed)
        install(TimingFromSetup)
        assertEquals(ServiceUnavailable, client.get("/").status)
    }

    @Test
    fun otherPluginsStillSeeAnAnsweredCall() = testApplication {
        val seen = mutableListOf<String>()
        install(closed)
        install(createApplicationPlugin("Log") {
            onCall { call -> seen += "onCall, 이미 답했나: ${call.isHandled}" }
            on(ResponseSent) { call -> seen += "보냄 ${call.response.status()?.value}" }
        })
        routing { get("/") { seen += "우리 코드" } }
        client.get("/")
        assertEquals(listOf("보냄 503", "onCall, 이미 답했나: true"), seen)
    }
}
