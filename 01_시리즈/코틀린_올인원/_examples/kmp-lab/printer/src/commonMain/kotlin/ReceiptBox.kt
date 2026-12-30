// region box
interface ReceiptBox {
    fun save(line: String)
    fun all(): List<String>
}

expect fun openReceiptBox(): ReceiptBox
// endregion

// region till
class Till(private val box: ReceiptBox) {
    fun sell(name: String, price: Int) = box.save("$name · ${won(price)}")

    fun report(): String = "[$deviceName] " + box.all().joinToString()
}
// endregion

fun sellTwo(): String {
    val till = Till(openReceiptBox())
    till.sell("아메리카노", 4_500)
    till.sell("케이크 세트", 12_000)
    return till.report()
}
