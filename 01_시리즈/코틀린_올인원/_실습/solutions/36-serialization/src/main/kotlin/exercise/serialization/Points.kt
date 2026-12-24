package exercise.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

enum class Level { BASIC, GOLD }

@Serializable
data class PointCard(
    @SerialName("owner_name") @JsonNames("nick") val owner: String,
    val points: Int,
    val level: Level = Level.BASIC,
)

private val fromCompany = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

fun writeCard(card: PointCard): String = Json.encodeToString(card)

fun readCard(text: String): PointCard = fromCompany.decodeFromString(text)

@Serializable
sealed interface PointEvent

@Serializable
@SerialName("earn")
data class Earned(val points: Int) : PointEvent

@Serializable
@SerialName("spend")
data class Spent(val points: Int, val at: String) : PointEvent

@Serializable
@SerialName("unknown")
private data object UnknownEvent : PointEvent

private val historyJson = Json {
    classDiscriminator = "kind"
    ignoreUnknownKeys = true
    serializersModule = SerializersModule {
        polymorphic(PointEvent::class) { defaultDeserializer { UnknownEvent.serializer() } }
    }
}

fun writeHistory(events: List<PointEvent>): String = historyJson.encodeToString(events)

fun balanceOf(history: String): Int = historyJson.decodeFromString<List<PointEvent>>(history).sumOf { event ->
    when (event) {
        is Earned -> event.points
        is Spent -> -event.points
        UnknownEvent -> 0
    }
}

data class Won(val amount: Int)

object WonAsText : KSerializer<Won> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("exercise.WonAsText", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Won) {
        val grouped = value.amount.toString().reversed().chunked(3).joinToString(",").reversed()
        encoder.encodeString("${grouped}원")
    }

    override fun deserialize(decoder: Decoder): Won {
        val text = decoder.decodeString()
        val amount = if (text.endsWith("원")) text.removeSuffix("원").replace(",", "").toIntOrNull() else null
        return Won(amount ?: throw SerializationException("금액이 아니에요"))
    }
}

fun cardFromCustomer(text: String): PointCard? {
    val card = try {
        readCard(text)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return card.takeIf { it.owner.isNotBlank() && it.points >= 0 }
}
