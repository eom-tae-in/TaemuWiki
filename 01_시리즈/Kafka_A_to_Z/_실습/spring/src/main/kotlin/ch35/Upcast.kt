package ch35

import lab.Lab.say
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode

private val json = JsonMapper.builder().build()

/** 업무 코드가 아는 모양은 가장 새것 하나뿐이에요. */
data class RideReturned(val eventId: String, val rideId: String, val seconds: Int, val station: String)

// #region upcast
/** 한 판씩 올려요. 새 판이 생기면 줄 하나만 더해요. */
private val steps: Map<Int, (ObjectNode) -> Unit> = mapOf(
    1 to { v -> v.put("station", "모름") },                      // 1판 → 2판
    2 to { v ->                                                // 2판 → 3판
        v.put("seconds", v.remove("minutes").asInt() * 60)
    },
)
private const val LATEST = 3

fun read(body: String): RideReturned {
    val v = json.readTree(body) as ObjectNode
    var version = v.path("schemaVersion").asInt(1)             // 안 적혀 있으면 1판
    require(version <= LATEST) { "${version}판은 몰라요. 받는 쪽을 먼저 배포해요" }
    while (version < LATEST) steps.getValue(version++)(v)
    return RideReturned(v["eventId"].asString(), v["rideId"].asString(),
        v["seconds"].asInt(), v["station"].asString())
}
// #endregion

// #region content
/** 같은 사건인지 견줄 때는 받은 글자가 아니라 올린 뒤의 업무 값을 봐요. */
fun content(r: RideReturned) = "${r.rideId}|${r.seconds}"
// #endregion

fun main() {
    val first = """{"eventId":"E1","rideId":"R1","minutes":40}"""
    val again = """{"schemaVersion":3,"eventId":"E1","rideId":"R1","seconds":2400,"station":"시청역"}"""
    for (body in listOf(first, """{"schemaVersion":2,"eventId":"E2","rideId":"R2","minutes":30,"station":"광화문"}""", again)) say("%s", read(body))
    say("4판이 오면  %s", runCatching { read("""{"schemaVersion":4}""") }.exceptionOrNull()?.message)
    say("%nE1을 배포 뒤에 다시 보냄. 같은 사건인가요?")
    say("  받은 글자를 견줌      %s", if (first == again) "같음" else "다름 → 가짜 충돌")
    say("  올린 뒤 업무 값을 견줌  %s", if (content(read(first)) == content(read(again))) "같음 → REPLAY" else "다름")
}
