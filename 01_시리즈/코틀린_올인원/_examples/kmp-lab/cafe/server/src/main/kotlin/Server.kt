import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing

// region server
fun Application.orders() = routing {
    post("/orders/{menu}/{cups}") {
        val order = Order(call.parameters["menu"]!!, call.parameters["cups"]!!.toInt())
        when (val problem = order.problem()) {
            null -> call.respondText("받았어요")
            else -> call.respondText(problem, status = HttpStatusCode.BadRequest)
        }
    }
}

fun main() {
    embeddedServer(CIO, port = 8080, module = Application::orders).start(wait = true)
}
// endregion
