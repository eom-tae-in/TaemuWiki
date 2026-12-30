package cafe

// region receipt
class Receipt(private val table: Int) {
    private val lines = mutableListOf<String>()
    fun add(name: String, price: Int) { lines += "$name ${price}원" }
    fun print(): String = "$table 번 자리: ${lines.joinToString()}"
}

fun total(price: Int, count: Int): Int = price * count
// endregion
