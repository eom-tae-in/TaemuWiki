// 노트: 36-05_KSerializer로_직렬화기_만들기
package ser

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlin.jvm.JvmInline

// region won
@Serializable
@JvmInline
value class Won(val amount: Int)

@Serializable
data class PriceTag(val menu: String, val price: Won)
// endregion

data class Color(val red: Int, val green: Int, val blue: Int)

// region color
object ColorAsHex : KSerializer<Color> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("cafe.ColorAsHex", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Color) {
        val parts = listOf(value.red, value.green, value.blue)
        encoder.encodeString(parts.joinToString("", prefix = "#") { it.toByte().toHexString() })
    }

    override fun deserialize(decoder: Decoder): Color {
        val (red, green, blue) = decoder.decodeString().removePrefix("#").chunked(2).map { it.hexToInt() }
        return Color(red, green, blue)
    }
}
// endregion

// region use
@Serializable
data class Theme(
    val name: String,
    @Serializable(with = ColorAsHex::class) val main: Color,
    val accents: List<@Serializable(with = ColorAsHex::class) Color> = emptyList(),
)
// endregion

// region hours
@Serializable(with = OpenHoursSerializer::class)
class OpenHours(text: String) {
    val open: Int = text.substringBefore("-").toInt()
    val close: Int = text.substringAfter("-").toInt()
}
// endregion

// region paper
@Serializable
@SerialName("OpenHours")
private data class HoursOnPaper(val open: Int, val close: Int) {
    init {
        require(open < close) { "여는 시각이 닫는 시각보다 늦어요" }
    }
}
// endregion

// region surrogate
object OpenHoursSerializer : KSerializer<OpenHours> {
    private val paper = HoursOnPaper.serializer()

    override val descriptor: SerialDescriptor = SerialDescriptor("cafe.OpenHours", paper.descriptor)

    override fun serialize(encoder: Encoder, value: OpenHours) =
        encoder.encodeSerializableValue(paper, HoursOnPaper(value.open, value.close))

    override fun deserialize(decoder: Decoder): OpenHours {
        val onPaper = decoder.decodeSerializableValue(paper)
        return OpenHours("${onPaper.open}-${onPaper.close}")
    }
}
// endregion

// region one-or-many
object OneOrMany : JsonTransformingSerializer<List<String>>(ListSerializer(String.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        element as? JsonArray ?: JsonArray(listOf(element))
}

@Serializable
data class Tagged(@Serializable(with = OneOrMany::class) val tags: List<String>)
// endregion
