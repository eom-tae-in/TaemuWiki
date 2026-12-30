package exercise.cafe

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.util.getOrFail
import io.micrometer.core.instrument.Counter
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

fun interface Points {
    suspend fun of(member: Int): Int
}

@Serializable
data class Move(val status: Status)

@Serializable
data class Problem(val messages: List<String>)

@Serializable
data class Home(val ready: List<Order>, val points: Int?)

fun Application.cafe(orders: Orders, points: Points, meters: PrometheusMeterRegistry) {
    install(ContentNegotiation) { json() }
    observe(meters)
    answerProblems()
    routing {
        orderRoutes(orders, meters.counter("cafe.orders"))
        get("/home") {
            call.respond(home(orders, points, call.parameters.getOrFail<Int>("member")))
        }
        get("/metrics") { call.respondText(meters.scrape()) }
    }
}

private fun Route.orderRoutes(orders: Orders, placed: Counter) = route("/orders") {
    post {
        val order = call.receive<NewOrder>()
        val problems = order.problems()
        if (problems.isNotEmpty()) refuse(HttpStatusCode.BadRequest, problems)

        val added = orders.add(order)
        placed.increment()
        call.response.header(HttpHeaders.Location, "/orders/${added.id}")
        call.respond(HttpStatusCode.Created, added)
    }

    get {
        val status = call.parameters["status"]?.let { call.parameters.getOrFail<Status>("status") }
        call.respond(orders.list(status))
    }

    get("/{id}") { call.respond(orders.get(call.parameters.getOrFail<Int>("id"))) }

    put("/{id}/status") {
        val order = orders.get(call.parameters.getOrFail<Int>("id"))
        val next = call.receive<Move>().status
        val moved = order.status.canMoveTo(next) && orders.move(order.id, order.status, next)
        if (!moved) refuse(HttpStatusCode.Conflict, "${order.status} 다음에 ${next} 상태가 될 수 없어요")
        call.respond(order.copy(status = next))
    }
}

private suspend fun Orders.get(id: Int): Order =
    find(id) ?: refuse(HttpStatusCode.NotFound, "${id}번 주문이 없어요")

/** 점수는 곁들이는 값이라, 늦거나 끊기면 없이 보여 준다. */
private suspend fun home(orders: Orders, points: Points, member: Int): Home = coroutineScope {
    val ready = async { orders.list(Status.READY) }
    val score = async { points.ofOrNull(member) }
    Home(ready.await(), score.await())
}

private suspend fun Points.ofOrNull(member: Int): Int? =
    withTimeoutOrNull(300.milliseconds) {
        try {
            of(member)
        } catch (offline: IOException) {
            null
        }
    }
