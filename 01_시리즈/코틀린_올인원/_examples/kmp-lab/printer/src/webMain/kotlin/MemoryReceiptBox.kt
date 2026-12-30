// region box
class MemoryReceiptBox : ReceiptBox {
    private val lines = mutableListOf<String>()
    override fun save(line: String) { lines += line }
    override fun all(): List<String> = lines.toList()
}

actual fun openReceiptBox(): ReceiptBox = MemoryReceiptBox()
// endregion
