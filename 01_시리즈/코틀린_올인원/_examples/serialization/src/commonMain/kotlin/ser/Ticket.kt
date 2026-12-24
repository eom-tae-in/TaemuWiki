// 노트: 36-07_직렬화_플러그인의_생성_코드(심화)
package ser

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure

// region ticket
@Serializable
data class Ticket(val movie: String, val seats: Int = 1)
// endregion

// region room
@Serializable
class Room(val inner: Room? = null)
// endregion

// region by-hand
object TicketByHand : KSerializer<Ticket> {
    override val descriptor = buildClassSerialDescriptor("ser.Ticket") {
        element<String>("movie")
        element<Int>("seats", isOptional = true)
    }

    override fun serialize(encoder: Encoder, value: Ticket) = encoder.encodeStructure(descriptor) {
        encodeStringElement(descriptor, 0, value.movie)
        if (shouldEncodeElementDefault(descriptor, 1) || value.seats != 1) {
            encodeIntElement(descriptor, 1, value.seats)
        }
    }

    override fun deserialize(decoder: Decoder): Ticket = decoder.decodeStructure(descriptor) { readTicket() }
}
// endregion

// region read
private fun CompositeDecoder.readTicket(): Ticket {
    val shape = TicketByHand.descriptor
    var movie: String? = null
    var seats = 1
    while (true) {
        when (val index = decodeElementIndex(shape)) {
            0 -> movie = decodeStringElement(shape, 0)
            1 -> seats = decodeIntElement(shape, 1)
            CompositeDecoder.DECODE_DONE -> break
            else -> throw SerializationException("모르는 번호: $index")
        }
    }
    return Ticket(movie ?: throw SerializationException("movie가 없어요"), seats)
}
// endregion
