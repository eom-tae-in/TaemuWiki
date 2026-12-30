// 노트: 35-03_난수·UUID·수학·인코딩
package core.stdlib

import kotlin.io.encoding.Base64
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.uuid.Uuid

// region lottery
fun drawWinners(people: List<String>, count: Int, random: Random = Random.Default): List<String> =
    people.shuffled(random).take(count)
// endregion

// region order
data class OrderCard(val menu: String, val id: Uuid = Uuid.generateV7())

fun findCard(cards: List<OrderCard>, idText: String): OrderCard? =
    Uuid.parseOrNull(idText)?.let { id -> cards.find { it.id == id } }
// endregion

// region seat
fun seatAfter(seat: Int, move: Int, seats: Int): Int = (seat + move).mod(seats)
// endregion

// region discount
fun discounted(price: Int, percent: Int): Int = (price * (100 - percent) / 100.0).roundToInt()
// endregion

// region qr
fun toQrText(note: String): String = Base64.UrlSafe.encode(note.encodeToByteArray())

fun fromQrText(text: String): String = Base64.UrlSafe.decode(text).decodeToString()
// endregion

// region color
fun colorCode(red: Int, green: Int, blue: Int): String =
    "#" + byteArrayOf(red.toByte(), green.toByte(), blue.toByte()).toHexString()
// endregion
