package cafe

import io.ktor.server.application.Application
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

// region hello
fun main() {
    embeddedServer(CIO, port = 8080, module = Application::hello)
        .start(wait = true)
}

fun Application.hello() {
    routing {
        get("/hello") { call.respondText("어서 오세요") }
    }
}
// endregion
