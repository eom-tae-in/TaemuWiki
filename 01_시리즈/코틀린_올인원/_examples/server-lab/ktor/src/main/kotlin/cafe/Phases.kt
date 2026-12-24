package cafe

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.ApplicationCallPipeline.ApplicationPhase.Call
import io.ktor.server.application.ApplicationCallPipeline.ApplicationPhase.Fallback
import io.ktor.server.application.ApplicationCallPipeline.ApplicationPhase.Monitoring
import io.ktor.server.application.ApplicationCallPipeline.ApplicationPhase.Plugins
import io.ktor.server.application.ApplicationCallPipeline.ApplicationPhase.Setup
import io.ktor.server.application.call
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.CallSetup
import io.ktor.server.response.ApplicationSendPipeline.Phases.Transform
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.util.AttributeKey
import io.ktor.util.pipeline.PipelinePhase
import kotlin.time.TimeMark

// region phases
fun Application.phases(log: (String) -> Unit) {
    intercept(Monitoring) {
        log("Monitoring 들어감")
        proceed()
        log("Monitoring 나옴")
    }
    intercept(Setup) { log("Setup") }
    intercept(Plugins) { log("Plugins") }
    intercept(Fallback) { log("Fallback") }
    sendPipeline.intercept(Transform) { log("  보내기 Transform") }

    routing {
        get("/latte") {
            log("Call: 우리 코드")
            call.respondText("라테")
            log("Call: 답한 뒤")
        }
    }
}
// endregion

// region early
fun Application.closedOnMonday(isMonday: () -> Boolean) {
    intercept(Plugins) {
        if (isMonday()) {
            call.respondText("월요일은 쉬어요")
            finish()   // 남은 단계를 건너뛴다
        }
    }
}
// endregion

// region own
val Audit = PipelinePhase("Audit")

fun Application.audit(log: (String) -> Unit) {
    insertPhaseBefore(Call, Audit)
    intercept(Audit) { log("Audit") }
}
// endregion

// region early-timing
val TimingFromSetup = createApplicationPlugin("Timing", ::TimingConfig) {
    val clock = pluginConfig.clock
    val started = AttributeKey<TimeMark>("started")

    on(CallSetup) { call -> call.attributes.put(started, clock.markNow()) }
    onCallRespond { call, _ ->
        val spent = call.attributes[started].elapsedNow().inWholeMilliseconds
        call.response.headers.append("Server-Timing", "app;dur=$spent")
    }
}
// endregion

fun ApplicationCallPipeline.phaseNames(): List<String> = items.map { it.name }
