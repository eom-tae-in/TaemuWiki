import kotlinx.coroutines.delay

// region sync
suspend fun sendWithRetry(send: suspend () -> Boolean): Int {
    var tries = 1
    while (!send()) {
        delay(60_000)
        tries++
    }
    return tries
}
// endregion
