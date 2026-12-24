@file:OptIn(ExperimentalSerializationApi::class)

package ser

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@Serializable
private data class WithoutNumbers(val sensor: String, val celsius: Double, val at: Long)

@Serializable
private data class NeedsHumidity(@ProtoNumber(1) val sensor: String, @ProtoNumber(4) val humidity: Int)

@Serializable
private data class Renamed(@SerialName("sensor") val place: String, val celsius: Double, val at: Long)

class FormatFactsTest {
    private val reading = Reading("입구", celsius = 3.5, at = 1_798_088_400_000)

    @Test
    fun numbersFollowOrderWhenMissing() {
        assertContentEquals(
            ProtoBuf.encodeToByteArray(reading),
            ProtoBuf.encodeToByteArray(WithoutNumbers("입구", 3.5, 1_798_088_400_000)),
        )
    }

    @Test
    fun protoBufNeedsDefaultsToo() {
        assertFailsWith<SerializationException> {
            ProtoBuf.decodeFromByteArray<NeedsHumidity>(ProtoBuf.encodeToByteArray(reading))
        }
    }

    @Test
    fun cborFindsByName() {
        val bytes = Cbor.encodeToByteArray(reading)
        assertEquals("입구", Cbor.decodeFromByteArray<Renamed>(bytes).place)
    }

    @Test
    fun handMadeSerializerWorksInOtherFormats() {
        val theme = Theme("가을", Color(255, 140, 0))
        assertEquals(theme, Cbor.decodeFromByteArray(Cbor.encodeToByteArray(theme)))
        assertEquals(theme, ProtoBuf.decodeFromByteArray(ProtoBuf.encodeToByteArray(theme)))
    }
}
