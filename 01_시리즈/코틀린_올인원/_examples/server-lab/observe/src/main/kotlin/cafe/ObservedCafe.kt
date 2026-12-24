package cafe

import io.ktor.http.HttpHeaders
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.metrics.micrometer.MicrometerMetrics
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.util.UUID
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

// region install
fun Application.observe(meters: MeterRegistry) {
    install(CallId) {
        header(HttpHeaders.XRequestId)   // 받은 번호를 쓰고 답에도 적는다
        generate { UUID.randomUUID().toString() }
    }
    install(CallLogging) { callIdMdc("request") }
    install(MicrometerMetrics) { registry = meters }
}
// endregion

private val log = LoggerFactory.getLogger("cafe")

// region route
fun Route.menu() {
    get("/menu/{name}") {
        log.info("값을 물어봐요")
        delay(10)   // 다른 스레드에서 깨어날 수 있다
        log.info("값을 알아냈어요")
        call.respondText("${call.parameters["name"]} 4500원")
    }
}
// endregion

fun main() {
    val meters = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)
    embeddedServer(Netty, port = 8080, host = "127.0.0.1") {
        observe(meters)
        routing {
            menu()
            get("/metrics") { call.respondText(meters.scrape()) }
        }
    }.start(wait = true)
}
