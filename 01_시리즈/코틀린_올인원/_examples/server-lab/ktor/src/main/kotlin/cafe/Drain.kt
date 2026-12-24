package cafe

import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.ApplicationStopPreparing
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.MonitoringEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

// region drain
class DrainConfig {
    var limit: Duration = 10.seconds
}

val Drain = createApplicationPlugin("Drain", ::DrainConfig) {
    val limit = pluginConfig.limit
    val running = MutableStateFlow(0)

    application.intercept(ApplicationCallPipeline.Setup) {
        running.update { it + 1 }
        try { proceed() } finally { running.update { it - 1 } }
    }
    on(MonitoringEvent(ApplicationStopPreparing)) {
        runBlocking {
            withTimeoutOrNull(limit) { running.first { it == 0 } }
        }
    }
}
// endregion
