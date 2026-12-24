package exercise.cafe

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.metrics.micrometer.MicrometerMetrics
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.micrometer.core.instrument.MeterRegistry
import java.util.UUID

/** 손님에게 까닭을 알려 주고 그만두는 예외 */
class Refusal(val status: HttpStatusCode, val messages: List<String>) : RuntimeException(messages.joinToString())

fun refuse(status: HttpStatusCode, messages: List<String>): Nothing = throw Refusal(status, messages)

fun refuse(status: HttpStatusCode, message: String): Nothing = refuse(status, listOf(message))

fun Application.answerProblems() = install(StatusPages) {
    exception<Refusal> { call, refusal ->
        call.respond(refusal.status, Problem(refusal.messages))
    }
    exception<BadRequestException> { call, _ ->
        call.respond(HttpStatusCode.BadRequest, Problem(listOf("요청을 읽지 못했어요")))
    }
    exception<Throwable> { call, cause ->
        call.application.log.error("처리하지 못한 예외", cause)
        call.respond(HttpStatusCode.InternalServerError, Problem(listOf("잠시 뒤에 다시 해 주세요")))
    }
}

fun Application.observe(meters: MeterRegistry) {
    install(CallId) {
        header(HttpHeaders.XRequestId)
        generate { UUID.randomUUID().toString() }
    }
    install(CallLogging) { callIdMdc("request") }
    install(MicrometerMetrics) { registry = meters }
}
