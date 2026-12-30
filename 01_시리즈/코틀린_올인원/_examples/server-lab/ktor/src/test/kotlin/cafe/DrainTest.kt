package cafe

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class DrainTest {
    private fun slowCafe(arrived: CompletableDeferred<Unit>) = embeddedServer(Netty, port = 0) {
        install(Drain)
        routing {
            get("/slow") {
                arrived.complete(Unit)
                delay(300.milliseconds)
                call.respondText("라테")
            }
        }
    }

    // region drain
    @Test
    fun theRunningOrderIsFinishedBeforeClosing() = runBlocking {
        val arrived = CompletableDeferred<Unit>()
        val server = slowCafe(arrived).startSuspend()
        val port = server.engine.resolvedConnectors().single().port
        val client = HttpClient()

        val slow = "http://127.0.0.1:$port/slow"
        val order = async { client.get(slow).bodyAsText() }
        arrived.await()   // 주문이 서버에 닿았다
        server.stopSuspend(gracePeriodMillis = 100, timeoutMillis = 1_000)

        assertEquals("라테", order.await())
        client.close()
    }
    // endregion
}
