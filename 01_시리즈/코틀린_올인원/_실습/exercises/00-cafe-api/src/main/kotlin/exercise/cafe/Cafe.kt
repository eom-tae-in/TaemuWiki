package exercise.cafe

import io.ktor.server.application.Application
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import kotlinx.serialization.Serializable

/** 회원의 점수를 아는 다른 서버. 늦거나, 끊기면 IOException을 던져요. */
fun interface Points {
    suspend fun of(member: Int): Int
}

/** PUT /orders/{id}/status 의 본문 */
@Serializable
data class Move(val status: Status)

/** 실패했을 때의 답 */
@Serializable
data class Problem(val messages: List<String>)

/** GET /home 의 답. 점수를 모르면 null */
@Serializable
data class Home(val ready: List<Order>, val points: Int?)

/** 3단계에서 6단계. 플러그인과 주소를 여기서 이어요. 함수와 파일은 마음껏 나눠요. */
fun Application.cafe(orders: Orders, points: Points, meters: PrometheusMeterRegistry) {
    TODO("3단계: ContentNegotiation을 끼우고 주소 셋부터 만들어요")
}
