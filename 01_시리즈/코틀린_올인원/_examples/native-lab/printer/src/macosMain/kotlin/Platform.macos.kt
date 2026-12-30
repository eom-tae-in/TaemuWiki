import platform.Foundation.NSLock
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSLocale
import platform.Foundation.numberWithInt

actual val deviceName: String = "Kotlin/Native " + NSProcessInfo.processInfo.operatingSystemVersionString

actual fun won(amount: Int): String {
    val formatter = NSNumberFormatter().apply {
        numberStyle = NSNumberFormatterDecimalStyle
        locale = NSLocale("ko_KR")
    }
    return formatter.stringFromNumber(NSNumber.numberWithInt(amount)) + "원"
}

actual class ReceiptLock {
    private val lock = NSLock()
    actual fun lock() = lock.lock()
    actual fun unlock() = lock.unlock()
}

class MemoryReceiptBox : ReceiptBox {
    private val lines = mutableListOf<String>()
    override fun save(line: String) { lines += line }
    override fun all(): List<String> = lines.toList()
}

actual fun openReceiptBox(): ReceiptBox = MemoryReceiptBox()

fun main() = println(sellTwo())
