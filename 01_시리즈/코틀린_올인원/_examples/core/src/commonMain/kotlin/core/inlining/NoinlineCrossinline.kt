// 노트: 17-04_noinline과_crossinline
package core.inlining

// region noinline
class Buttons {
    private val actions = mutableListOf<() -> Unit>()

    fun keep(action: () -> Unit) {
        actions += action
    }

    fun clickAll() = actions.forEach { it() }
}

inline fun addButton(buttons: Buttons, label: () -> String, noinline onClick: () -> Unit): String {
    buttons.keep(onClick)
    return "버튼 ${label()}"
}
// endregion

// region crossinline
interface Task {
    fun run()
}

inline fun task(log: MutableList<String>, crossinline body: () -> Unit): Task = object : Task {
    override fun run() {
        log += "시작"
        body()
        log += "끝"
    }
}

fun taskExample(): List<String> {
    val log = mutableListOf<String>()
    val task = task(log) {
        if (log.size > 5) return@task
        log += "일 ${log.size}"
    }
    log += "만들기만 함"
    task.run()
    task.run()
    return log
}
// endregion

// region noinline-default
inline fun <T> tryOrNull(block: () -> T, noinline onFailure: ((Throwable) -> Unit)? = null): T? =
    try {
        block()
    } catch (failure: IllegalArgumentException) {
        onFailure?.invoke(failure)
        null
    }
// endregion
