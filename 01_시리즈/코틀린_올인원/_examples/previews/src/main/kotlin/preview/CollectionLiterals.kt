// 노트: 23-01_컬렉션_리터럴
package preview.literals

// region basic
val fruits = ["귤", "배", "감"]
val scores: Set<Int> = [90, 80, 90]
val todo: MutableList<String> = []
val prices: IntArray = [4500, 5000]

fun total(prices: List<Int>): Int = prices.sum()
val sum = total([4500, 5000])
// endregion

// region custom
class Basket(val items: List<String>) {
    companion object {
        operator fun of(vararg items: String): Basket = Basket(items.toList())
    }
}

fun price(basket: Basket): Int = basket.items.size * 1000

val picnic: Basket = ["귤", "빵"]
val paid = price(["귤", "빵", "물"])
// endregion

// region nested
class Seats(vararg val rows: Row) {
    class Row(vararg val seats: Int) {
        companion object { operator fun of(vararg seats: Int) = Row(*seats) }
    }

    companion object { operator fun of(vararg rows: Row) = Seats(*rows) }
}

val room: Seats = [
    [1, 0, 1],
    [0, 0, 1],
]
// endregion
