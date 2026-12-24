package exercise.cafe

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.AppenderBase
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withTimeout
import org.slf4j.LoggerFactory

class CafeTest {
    private val orders = DbOrders(openDatabase("jdbc:h2:mem:cafe${System.nanoTime()};DB_CLOSE_DELAY=-1"))
    private val meters = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)

    private fun server(
        orders: Orders = this.orders,
        points: Points = Points { 120 },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application { cafe(orders, points, meters) }
        block()
    }

    private suspend fun ApplicationTestBuilder.order(body: String): HttpResponse =
        client.post("/orders") { contentType(ContentType.Application.Json); setBody(body) }

    private suspend fun ApplicationTestBuilder.move(id: Int, status: String): HttpResponse =
        client.put("/orders/$id/status") {
            contentType(ContentType.Application.Json)
            setBody("""{"status":"$status"}""")
        }

    @Test
    fun `3 - 주문하면 201과 새 주소를 준다`() = server {
        val answer = order("""{"menu":"라테","cups":2}""")

        assertEquals(HttpStatusCode.Created, answer.status)
        assertEquals("/orders/1", answer.headers[HttpHeaders.Location])
        assertEquals("""{"id":1,"menu":"라테","cups":2,"status":"WAITING"}""", answer.bodyAsText())
        assertEquals(answer.bodyAsText(), client.get("/orders/1").bodyAsText())
    }

    @Test
    fun `3 - 상태로 골라 본다`() = server {
        listOf("라테", "모카").forEach { orders.add(NewOrder(it)) }
        orders.move(1, Status.WAITING, Status.MAKING)

        assertEquals(
            """[{"id":2,"menu":"모카","cups":1,"status":"WAITING"}]""",
            client.get("/orders?status=WAITING").bodyAsText(),
        )
        assertContains(client.get("/orders").bodyAsText(), "라테")
    }

    @Test
    fun `3 - 상태를 바꾼다`() = server {
        orders.add(NewOrder("라테"))

        assertEquals("""{"id":1,"menu":"라테","cups":1,"status":"MAKING"}""", move(1, "MAKING").bodyAsText())
        assertEquals(Status.MAKING, orders.find(1)?.status)
    }

    @Test
    fun `4 - 없는 주문은 404`() = server {
        val answer = client.get("/orders/99")

        assertEquals(HttpStatusCode.NotFound, answer.status)
        assertEquals("""{"messages":["99번 주문이 없어요"]}""", answer.bodyAsText())
        assertEquals(HttpStatusCode.NotFound, move(99, "MAKING").status)
    }

    @Test
    fun `4 - 규칙에 안 맞으면 400과 까닭을 모두`() = server {
        val answer = order("""{"menu":"","cups":11}""")

        assertEquals(HttpStatusCode.BadRequest, answer.status)
        assertEquals(
            """{"messages":["메뉴를 적어 주세요","1잔에서 10잔까지 주문할 수 있어요"]}""",
            answer.bodyAsText(),
        )
        assertEquals(emptyList(), orders.list())
    }

    @Test
    fun `4 - 읽을 수 없는 요청도 400이고 안쪽 이야기를 흘리지 않는다`() = server {
        val answers = listOf(
            order("""{"menu":"""),
            order("""{"cups":1}"""),
            client.get("/orders/abc"),
            client.get("/orders?status=SLEEPING"),
        )
        answers.forEach { answer ->
            assertEquals(HttpStatusCode.BadRequest, answer.status)
            assertContains(answer.bodyAsText(), "messages")
            assertFalse("exercise.cafe" in answer.bodyAsText(), answer.bodyAsText())
        }
    }

    @Test
    fun `4 - 갈 수 없는 상태는 409`() = server {
        orders.add(NewOrder("라테"))

        assertEquals(HttpStatusCode.Conflict, move(1, "PICKED_UP").status)
        assertEquals(Status.WAITING, orders.find(1)?.status)
    }

    @Test
    fun `4 - 그사이 남이 바꿨으면 409`() = server(
        orders = object : Orders by orders {
            override suspend fun move(id: Int, from: Status, to: Status) = false
        },
    ) {
        orders.add(NewOrder("라테"))
        assertEquals(HttpStatusCode.Conflict, move(1, "MAKING").status)
    }

    @Test
    fun `5 - 첫 화면은 주문과 점수를 함께 준다`() = server {
        assertEquals("""{"ready":[],"points":120}""", client.get("/home?member=7").bodyAsText())
        assertEquals(HttpStatusCode.BadRequest, client.get("/home").status)
    }

    @Test
    fun `5 - 둘을 겹쳐서 물어본다`() {
        val listAsked = CompletableDeferred<Unit>()
        val pointsAsked = CompletableDeferred<Unit>()
        val waitsForPoints = object : Orders by orders {
            override suspend fun list(status: Status?): List<Order> {
                listAsked.complete(Unit)
                withTimeout(3000) { pointsAsked.await() }
                return emptyList()
            }
        }
        val waitsForList = Points {
            pointsAsked.complete(Unit)
            listAsked.await()
            7
        }
        server(waitsForPoints, waitsForList) {
            assertEquals("""{"ready":[],"points":7}""", client.get("/home?member=7").bodyAsText())
        }
    }

    @Test
    fun `5 - 점수 서버가 끊기면 점수 없이 준다`() = server(points = { throw IOException("끊김") }) {
        assertEquals("""{"ready":[],"points":null}""", client.get("/home?member=7").bodyAsText())
    }

    @Test
    fun `5 - 점수 서버가 답이 없으면 오래 기다리지 않는다`() = server(points = { awaitCancellation() }) {
        withTimeout(2000) {
            assertEquals("""{"ready":[],"points":null}""", client.get("/home?member=7").bodyAsText())
        }
    }

    @Test
    fun `6 - 요청 번호를 돌려준다`() = server {
        val given = client.get("/orders") { header("X-Request-ID", "r-1") }
        assertEquals("r-1", given.headers["X-Request-ID"])

        val first = assertNotNull(client.get("/orders").headers["X-Request-ID"])
        assertNotEquals(first, client.get("/orders").headers["X-Request-ID"])
    }

    @Test
    fun `6 - 받은 주문만 센다`() = server {
        order("""{"menu":"라테"}""")
        order("""{"menu":"모카"}""")
        order("""{"menu":"","cups":0}""")

        val metrics = client.get("/metrics").bodyAsText()
        assertContains(metrics, "cafe_orders_total 2.0")
        assertContains(metrics, "ktor_http_server_requests_seconds_count")
    }

    @Test
    fun `6 - 뜻밖의 예외는 로그에 번호와 함께 남고 손님에게는 안 보인다`() {
        val notebook = Notebook()
        val root = LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME) as Logger
        root.addAppender(notebook.apply { start() })
        val broken = object : Orders by orders {
            override suspend fun list(status: Status?): List<Order> = error("디스크가 가득 찼어요")
        }
        try {
            server(broken) {
                val answer = client.get("/orders") { header("X-Request-ID", "r-9") }
                assertEquals(HttpStatusCode.InternalServerError, answer.status)
                assertFalse("디스크" in answer.bodyAsText())
            }
        } finally {
            root.detachAppender(notebook)
        }
        val line = notebook.lines.single { it.level == Level.ERROR }
        assertEquals("r-9", line.mdcPropertyMap["request"])
        assertEquals("디스크가 가득 찼어요", line.throwableProxy?.message)
    }
}

/** 남긴 로그를 모은다. */
private class Notebook : AppenderBase<ILoggingEvent>() {
    val lines = CopyOnWriteArrayList<ILoggingEvent>()
    override fun append(event: ILoggingEvent) { event.mdcPropertyMap; lines += event }
}
