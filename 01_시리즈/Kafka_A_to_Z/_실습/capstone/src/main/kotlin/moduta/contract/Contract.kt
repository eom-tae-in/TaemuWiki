package moduta.contract

import java.time.Instant
import org.apache.kafka.clients.consumer.ConsumerRecord
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

const val RETURNS = "returns"          // 키: 지역과 대여. A:R1
const val BIKES = "bikes"              // 키: 지역과 자전거. A:B17
const val TRACE = "trace-id"
const val ORIGIN = "x-origin"          // 다시 넣은 레코드가 처음 있던 자리

// #region returned
/** 반납했다는 사실. 점수는 없어요. 얼마를 줄지는 보상 서비스가 정해요. */
data class RideReturned(
    val eventId: String, val tenantId: String, val rideId: String,
    val userId: String, val bikeId: String,
    val bikeVersion: Long, val returnedAt: Instant,
) {
    val key get() = "$tenantId:$rideId"
    /** 같은 사건인지 견줄 업무 값. 필드 순서나 추적 ID는 넣지 않아요. */
    val content get() =
        "$tenantId|$rideId|$userId|$bikeId|$bikeVersion|$returnedAt"
}
// #endregion

// #region changed
/** 자전거의 지금 상태 전체. 바뀐 부분만 보내지 않아서 하나를 놓쳐도 다음 것으로 맞춰져요. */
data class BikeChanged(
    val tenantId: String, val bikeId: String, val version: Long,
    val state: String, val rideId: String?,
) {
    val key get() = "$tenantId:$bikeId"
    val eventId get() = "$bikeId-v$version"
}
// #endregion

/** 모양이 틀려서 다시 해도 안 되는 레코드 */
class BrokenContract(message: String) : RuntimeException(message)

/** 레코드가 앉은 자리와 추적 ID */
data class Origin(val at: String, val trace: String) {
    companion object {
        fun of(r: ConsumerRecord<*, *>) = Origin(header(r, ORIGIN) ?: "${r.topic()}-${r.partition()}@${r.offset()}", header(r, TRACE) ?: "없음")
        fun header(r: ConsumerRecord<*, *>, name: String) = r.headers().lastHeader(name)?.value()?.decodeToString()
    }
}

/** 이 회사의 사건을 글자로 바꾸고, 글자에서 되읽는 유일한 곳 */
object Contract {
    private const val VERSION = 1
    private val json = JsonMapper.builder().build()

    fun write(e: RideReturned): String = json.writeValueAsString(linkedMapOf(
        "eventId" to e.eventId, "eventType" to "RideReturned", "schemaVersion" to VERSION, "tenantId" to e.tenantId, "rideId" to e.rideId,
        "userId" to e.userId, "bikeId" to e.bikeId, "bikeVersion" to e.bikeVersion, "returnedAt" to e.returnedAt.toString()))

    fun write(b: BikeChanged): String = json.writeValueAsString(linkedMapOf(
        "eventId" to b.eventId, "eventType" to "BikeChanged", "schemaVersion" to VERSION, "tenantId" to b.tenantId, "bikeId" to b.bikeId,
        "version" to b.version, "state" to b.state, "rideId" to b.rideId))

    // #region read
    fun returned(body: String?): RideReturned = read(body, "RideReturned") { v ->
        RideReturned(v.text("eventId"), v.text("tenantId"), v.text("rideId"),
            v.text("userId"), v.text("bikeId"),
            v["bikeVersion"].asLong(), Instant.parse(v.text("returnedAt")))
    }

    private fun <T> read(body: String?, type: String, make: (JsonNode) -> T): T =
        try {
            val v = json.readTree(body ?: throw BrokenContract("값이 비었어요"))
            if (v.text("eventType") != type) throw BrokenContract("$type 이 아니에요")
            if (v["schemaVersion"].asInt() > VERSION)
                throw BrokenContract("${v["schemaVersion"]}판은 몰라요")
            make(v)
        } catch (e: BrokenContract) { throw e
        } catch (e: Exception) { throw BrokenContract("못 읽어요: ${e.message}") }
    // #endregion

    fun changed(body: String?): BikeChanged = read(body, "BikeChanged") { v ->
        BikeChanged(v.text("tenantId"), v.text("bikeId"), v["version"].asLong(), v.text("state"), v["rideId"]?.takeUnless { it.isNull }?.asString())
    }

    private fun JsonNode.text(name: String): String = this[name]?.takeUnless { it.isNull }?.asString() ?: throw BrokenContract("$name 이 없어요")
}
