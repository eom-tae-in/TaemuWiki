package cafe

import io.ktor.http.HttpStatusCode.Companion.BadRequest
import io.ktor.http.HttpStatusCode.Companion.Created
import io.ktor.http.HttpStatusCode.Companion.InternalServerError
import io.ktor.http.HttpStatusCode.Companion.NotFound
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.engine.defaultExceptionStatusCode
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.util.getOrFail

// region routes
fun Route.orderRoutes(orders: Orders) = route("/orders") {
    get { call.respond(orders.all()) }

    get("/{id}") {
        val id: Int = call.parameters.getOrFail<Int>("id")   // 아니면 400
        val order = orders.find(id)
            ?: throw NotFoundException("${id}번 주문이 없어요")
        call.respond(order)
    }

    get("/count") { call.respondText("${orders.all().size}건") }

    post {
        val added = orders.add(call.receive<NewOrder>())
        call.respond(Created, added)
    }
}
// endregion

// region errors
fun Application.answerErrors() = install(StatusPages) {
    exception<NotFoundException> { call, cause ->
        call.respondText(cause.message.orEmpty(), status = NotFound)
    }
    exception<BadRequestException> { call, cause ->
        val reason = generateSequence<Throwable>(cause) { it.cause }.last()
        call.respondText(reason.message.orEmpty(), status = BadRequest)
    }
    exception<Throwable> { call, cause ->
        val status = defaultExceptionStatusCode(cause) ?: InternalServerError
        if (status == InternalServerError) {
            call.application.log.error("처리하지 못한 예외", cause)
        }
        call.respondText(status.description, status = status)
    }
}
// endregion
