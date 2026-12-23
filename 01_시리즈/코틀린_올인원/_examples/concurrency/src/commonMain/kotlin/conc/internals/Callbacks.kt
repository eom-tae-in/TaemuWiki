// 노트: 28-05_콜백을_중단_함수로_감싸기
package conc.internals

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

// region camera
class Photo(val name: String) {
    var closed = false
        private set

    fun close() { closed = true }
}

interface PhotoCallback {
    fun onReady(photo: Photo)

    fun onError(cause: Exception)
}

class Camera {
    private val callbacks = mutableListOf<PhotoCallback>()
    val waitingCount get() = callbacks.size

    fun takePicture(callback: PhotoCallback) { callbacks += callback }

    fun cancel(callback: PhotoCallback) { callbacks -= callback }

    fun deliver(photo: Photo) = callbacks.toList().forEach { callbacks -= it; it.onReady(photo) }

    fun breakDown() = callbacks.toList().forEach { callbacks -= it; it.onError(IllegalStateException("렌즈 고장")) }
}
// endregion

// region deaf
suspend fun Camera.photoDeaf(): Photo = suspendCoroutine { continuation ->
    takePicture(object : PhotoCallback {
        override fun onReady(photo: Photo) = continuation.resume(photo)
        override fun onError(cause: Exception) = continuation.resumeWithException(cause)
    })
}
// endregion

// region photo
suspend fun Camera.photo(): Photo = suspendCancellableCoroutine { continuation ->
    val callback = object : PhotoCallback {
        override fun onReady(photo: Photo) = continuation.resume(photo)
        override fun onError(cause: Exception) = continuation.resumeWithException(cause)
    }
    takePicture(callback)
    continuation.invokeOnCancellation { cancel(callback) }
}
// endregion

// region photo-safe
suspend fun Camera.photoClosing(): Photo = suspendCancellableCoroutine { continuation ->
    val callback = object : PhotoCallback {
        override fun onReady(photo: Photo) =
            continuation.resume(photo) { _, unused, _ -> unused.close() }

        override fun onError(cause: Exception) = continuation.resumeWithException(cause)
    }
    takePicture(callback)
    continuation.invokeOnCancellation { cancel(callback) }
}
// endregion
