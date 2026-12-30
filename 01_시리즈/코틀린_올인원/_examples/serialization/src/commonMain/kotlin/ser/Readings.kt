// 노트: 36-06_JSON_외_직렬화_형식
@file:OptIn(ExperimentalSerializationApi::class)

package ser

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.properties.Properties
import kotlinx.serialization.properties.encodeToStringMap
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber

// region reading
@Serializable
data class Reading(
    @ProtoNumber(1) val sensor: String,
    @ProtoNumber(2) val celsius: Double,
    @ProtoNumber(3) val at: Long,
)
// endregion

// region sizes
fun sizesOf(reading: Reading): Map<String, Int> = mapOf(
    "JSON" to Json.encodeToString(reading).encodeToByteArray().size,
    "CBOR" to Cbor.encodeToByteArray(reading).size,
    "ProtoBuf" to ProtoBuf.encodeToByteArray(reading).size,
)
// endregion

// region next-version
@Serializable
data class ReadingV2(
    @ProtoNumber(1) val place: String,
    @ProtoNumber(3) val at: Long,
    @ProtoNumber(4) val humidity: Int = -1,
)

fun upgrade(bytes: ByteArray): ReadingV2 = ProtoBuf.decodeFromByteArray(bytes)
// endregion

// region flat
fun flat(order: Order): Map<String, String> = Properties.encodeToStringMap(order)
// endregion
