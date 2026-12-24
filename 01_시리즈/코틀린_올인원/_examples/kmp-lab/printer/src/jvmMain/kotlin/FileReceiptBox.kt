// region box
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readLines

class FileReceiptBox(private val file: Path) : ReceiptBox {
    override fun save(line: String) = file.appendText(line + "\n")
    override fun all(): List<String> = file.readLines()
}

actual fun openReceiptBox(): ReceiptBox {
    val file = Files.createTempFile("receipts", ".txt")
    file.toFile().deleteOnExit()
    return FileReceiptBox(file)
}
// endregion
