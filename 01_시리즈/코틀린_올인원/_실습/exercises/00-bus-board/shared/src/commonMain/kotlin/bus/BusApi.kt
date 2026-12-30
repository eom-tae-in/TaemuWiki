package bus

import io.ktor.client.engine.HttpClientEngine
import kotlinx.serialization.Serializable

/** 서버가 보내는 버스 한 대. minutes는 지금부터 몇 분 뒤인지다 */
@Serializable
data class Coming(val bus: String, val minutes: Int)

class BusUnavailable(cause: Throwable) : Exception("버스 정보를 받지 못했어요", cause)

class BusApi(engine: HttpClientEngine, private val server: String) {
    /** GET {server}/stops/{stop}. 받지 못한 까닭이 무엇이든 BusUnavailable로 바꾼다. 취소는 그대로 둔다 */
    suspend fun load(stop: String): List<Coming> = TODO("1단계")
}
