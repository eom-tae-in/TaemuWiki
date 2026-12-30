import cafe.Receipt
import cafe.total

fun main() {
    val receipt = Receipt(table = 7)
    receipt.add("라떼", total(5_000, 2))
    println(receipt.print())
}
