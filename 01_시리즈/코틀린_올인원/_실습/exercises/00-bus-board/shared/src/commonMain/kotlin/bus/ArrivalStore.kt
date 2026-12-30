package bus

import kotlin.time.Instant
import kotlinx.serialization.Serializable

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

class ArrivalStore(private val shelf: Shelf) {
    /** 저장한 것이 없거나 읽을 수 없는 글이면 null */
    fun load(stop: String): Saved? = TODO("2단계")

    fun save(stop: String, saved: Saved): Unit = TODO("2단계")
}
