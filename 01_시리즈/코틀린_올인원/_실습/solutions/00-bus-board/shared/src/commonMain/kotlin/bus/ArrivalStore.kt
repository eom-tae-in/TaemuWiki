package bus

import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** 플랫폼이 건네는 재료. 글을 넣고 꺼내기만 한다 */
interface Shelf {
    fun read(stop: String): String?
    fun write(stop: String, text: String)
}

class MemoryShelf : Shelf {
    private val texts = mutableMapOf<String, String>()
    override fun read(stop: String): String? = texts[stop]
    override fun write(stop: String, text: String) { texts[stop] = text }
}

@Serializable
data class Arrival(val bus: String, val at: Instant)

@Serializable
data class Saved(val savedAt: Instant, val arrivals: List<Arrival>)

// region store
class ArrivalStore(private val shelf: Shelf) {
    fun load(stop: String): Saved? {
        val text = shelf.read(stop) ?: return null
        return try {
            Json.decodeFromString<Saved>(text)
        } catch (_: SerializationException) {
            null
        }
    }

    fun save(stop: String, saved: Saved) = shelf.write(stop, Json.encodeToString(saved))
}
// endregion
