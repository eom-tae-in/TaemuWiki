package cafe

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.net.URI
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable

@Serializable
data class Menu(val name: String, val price: Int)

// region main
fun main() {
    val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
        install(ContentNegotiation) { json() }
        routing { get("/menu") { call.respond(Menu("라테", 4500)) } }
    }.start()

    val address = runBlocking { server.engine.resolvedConnectors().first() }
    val menu = URI("http://127.0.0.1:${address.port}/menu").toURL()
    val answer = menu.readText()

    val started = ProcessHandle.current().info().startInstant().get()
    val taken = Duration.between(started, Instant.now())
    println("$answer ${taken.toMillis()}ms")
    server.stop()
}
// endregion
