package cafe

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

// region open
fun Application.open() {
    val name = environment.config.property("cafe.name").getString()
    val badge = environment.config.property("cafe.badge").getString()

    install(Drain)
    cafe()
    routing {
        get("/health") { call.respondText("ok") }
        route("/kitchen") {
            install(StaffOnly) { this.badge = badge }
            get { call.respondText("$name 주방") }
        }
        get("/slow") { delay(2.seconds); call.respondText("오래 걸린 라테") }
    }
    monitor.subscribe(ApplicationStopping) { log.info("문을 닫아요") }
}
// endregion
