// 노트: 16-03_수신_객체와_this_해석
package core.extensions

// region smallest
class Greeter(val name: String) {
    fun greet(): String = "안녕, ${this.name}"
}

fun Greeter.greetTwice(): String = this.greet() + " " + greet()
// endregion

// region two-receivers
class Shop(val name: String, private val currency: String) {
    fun Int.priced(): String = "$this$currency"

    fun tag(price: Int): String = "$name ${price.priced()}"
}

val shopTag: String = Shop("다온카페", "원").tag(4_500)
// endregion

// region same-name
class Badge(val label: String) {
    val length: Int = 100

    fun String.describe(): List<Int> = listOf(length, this.length, this@Badge.length)

    fun show(): List<Int> = label.describe()
}
// endregion

// region labels
class Room(val name: String) {
    inner class Seat(val name: String) {
        fun String.tag(): String {
            val note: StringBuilder.() -> Unit = {
                append(this@tag).append(' ')
                append(this@Seat.name).append(' ')
                append(this@Room.name)
            }
            return StringBuilder().apply(note).toString()
        }

        fun ticket(): String = "좌석".tag()
    }
}

val seatTicket: String = Room("1관").Seat("A3").ticket()
// endregion

// region nearest-wins
fun nearestWins(): List<Int> = with("바깥") {
    listOf(1, 2, 3).let { numbers ->
        with(numbers) {
            listOf(size, length)
        }
    }
}
// endregion

// region member-extension-override
open class Sender {
    open fun Shape.send(): String = "보통: 도형"
    open fun Square.send(): String = "보통: 정사각형"
    fun deliver(shape: Shape): String = shape.send()
}

class FastSender : Sender() {
    override fun Shape.send(): String = "빠른: 도형"
    override fun Square.send(): String = "빠른: 정사각형"
}

fun senderExamples(): List<String> =
    listOf(Sender().deliver(Square(1)), FastSender().deliver(Square(1)))
// endregion
