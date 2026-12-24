// region save
fun save(receipt: String) {
    java.io.File("receipt.txt").writeText(receipt)
}
// endregion
