// 노트: 26-06_스레드_로컬과_MDC_전달
package conc.context

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ThreadContextElement
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.slf4j.MDC
import kotlin.coroutines.CoroutineContext

// region lost
val currentUser = ThreadLocal<String?>()

fun userIsLost(): List<String?> = runBlocking {
    currentUser.set("하늘")
    try {
        val here = currentUser.get()
        val there = withContext(Dispatchers.Default) { currentUser.get() }
        listOf(here, there)
    } finally {
        currentUser.remove()
    }
}
// endregion

// region leaks
fun userLeaksToNeighbor(): String? = runBlocking {
    try {
        launch {
            currentUser.set("하늘")
            yield()
        }
        var seenByNeighbor: String? = null
        launch { seenByNeighbor = currentUser.get() }.join()
        seenByNeighbor
    } finally {
        currentUser.remove()
    }
}
// endregion

// region carried
fun userIsCarried(): List<String?> = runBlocking {
    val inside = withContext(Dispatchers.Default + currentUser.asContextElement("하늘")) {
        val before = currentUser.get()
        val nested = withContext(Dispatchers.IO) { currentUser.get() }
        listOf(before, nested)
    }
    inside + currentUser.get()
}
// endregion

// region changed
fun changeUser(): List<String?> = runBlocking {
    withContext(currentUser.asContextElement("하늘")) {
        val changed = withContext(currentUser.asContextElement("바다")) { currentUser.get() }
        listOf(changed, currentUser.get())
    }
}
// endregion

// region element
class LoginUser(private val name: String) : ThreadContextElement<String?> {
    companion object Key : CoroutineContext.Key<LoginUser>

    override val key: CoroutineContext.Key<LoginUser> get() = Key

    override fun updateThreadContext(context: CoroutineContext): String? {
        val previous = currentUser.get()
        currentUser.set(name)
        return previous
    }

    override fun restoreThreadContext(context: CoroutineContext, oldState: String?) {
        currentUser.set(oldState)
    }
}
// endregion

// region mdc
fun requestIdInLogs(): List<String?> = runBlocking {
    MDC.put("requestId", "r-1")
    try {
        val lost = withContext(Dispatchers.Default) { MDC.get("requestId") }
        val kept = withContext(Dispatchers.Default + MDCContext()) { MDC.get("requestId") }
        listOf(lost, kept)
    } finally {
        MDC.clear()
    }
}
// endregion

// region mdc-put
fun putInsideCoroutine(): List<String?> = runBlocking {
    withContext(MDCContext(emptyMap())) {
        MDC.put("step", "결제")
        yield()
        val afterPut = MDC.get("step")
        val afterContext = withContext(MDCContext(mapOf("step" to "결제"))) {
            yield()
            MDC.get("step")
        }
        listOf(afterPut, afterContext)
    }
}
// endregion
