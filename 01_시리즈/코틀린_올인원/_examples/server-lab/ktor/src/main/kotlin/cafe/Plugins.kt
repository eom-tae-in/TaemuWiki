package cafe

import io.ktor.http.HttpStatusCode.Companion.Forbidden
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.response.respondText
import io.ktor.util.AttributeKey
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// region timing
class TimingConfig {
    var clock: TimeSource = TimeSource.Monotonic
}

val Timing = createApplicationPlugin("Timing", ::TimingConfig) {
    val clock = pluginConfig.clock
    val started = AttributeKey<TimeMark>("started")

    onCall { call -> call.attributes.put(started, clock.markNow()) }
    onCallRespond { call, _ ->
        val spent = call.attributes[started].elapsedNow().inWholeMilliseconds
        call.response.headers.append("Server-Timing", "app;dur=$spent")
    }
}
// endregion

// region staff
class StaffOnlyConfig {
    var badge: String = ""
}

val StaffOnly = createRouteScopedPlugin("StaffOnly", ::StaffOnlyConfig) {
    val badge = pluginConfig.badge
    require(badge.isNotEmpty()) { "StaffOnly에 badge를 적어 주세요" }

    onCall { call ->
        if (call.request.headers["X-Badge"] != badge) {
            call.respondText("직원만 들어와요", status = Forbidden)
        }
    }
}
// endregion
