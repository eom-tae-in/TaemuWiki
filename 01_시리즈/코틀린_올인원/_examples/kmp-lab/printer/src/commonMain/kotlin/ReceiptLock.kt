// region expect
expect class ReceiptLock() {
    fun lock()
    fun unlock()
}
// endregion

// region use
class Counter {
    private val lock = ReceiptLock()
    private var count = 0

    fun next(): Int {
        lock.lock()
        try {
            return ++count
        } finally {
            lock.unlock()
        }
    }
}
// endregion
