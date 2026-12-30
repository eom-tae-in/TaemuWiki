@file:OptIn(ExperimentalSerializationApi::class)

package ser

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingsTest {
    private val reading = Reading("입구", celsius = 3.5, at = 1_798_088_400_000)

    @Test
    fun sizes() {
        // region sizes
        assertEquals(mapOf("JSON" to 52, "CBOR" to 45, "ProtoBuf" to 24), sizesOf(reading))
        // endregion
        assertEquals("0a06ec9e85eab5ac110000000000000c401880b9aeb3aa34", ProtoBuf.encodeToByteArray(reading).toHexString())
        assertEquals(reading, Cbor.decodeFromByteArray(Cbor.encodeToByteArray(reading)))
    }

    @Test
    fun numbersNotNames() {
        // region next-version
        val old = ProtoBuf.encodeToByteArray(reading)

        assertEquals(ReadingV2("입구", at = 1_798_088_400_000), upgrade(old))
        // endregion
    }

    @Test
    fun flat() {
        assertEquals(
            mapOf("number" to "7", "items.0.menu" to "라테", "items.0.count" to "2", "memo" to "덜 달게"),
            flat(Order(7, listOf(OrderItem("라테", 2)), "덜 달게")),
        )
    }
}
