// 노트: 36-01_직렬화_개념
package ser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// region by-hand
data class PaperCard(val owner: String, val stamps: Int)

fun PaperCard.toLine(): String = "$owner,$stamps"

fun paperCardOf(line: String): PaperCard {
    val (owner, stamps) = line.split(",")
    return PaperCard(owner, stamps.toInt())
}
// endregion

// region generated
@Serializable
data class StampCard(val owner: String, val stamps: Int = 0)

fun save(card: StampCard): String = Json.encodeToString(card)

fun load(text: String): StampCard = Json.decodeFromString(text)
// endregion

// region shared
@Serializable
data class Guest(val name: String)

@Serializable
data class Table(val host: Guest, val payer: Guest)
// endregion
