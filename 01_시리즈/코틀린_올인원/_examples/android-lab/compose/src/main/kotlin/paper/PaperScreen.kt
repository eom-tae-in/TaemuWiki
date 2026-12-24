package paper

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// 화면 한 장. frame()을 부를 때마다 바뀐 곳을 다시 그린다. 안드로이드에서는 시스템이 1초에 60번 넘게 부른다.
class PaperScreen(scope: CoroutineScope, private val settle: () -> Unit) {
    private val root = Node("root")
    private val clock = BroadcastFrameClock()
    private val job = Job(scope.coroutineContext[Job])
    private val context = scope.coroutineContext + job + clock
    private val recomposer = Recomposer(context)
    private val composition = Composition(NodeApplier(root) { edits += it }, recomposer)
    private var time = 0L
    val edits = mutableListOf<String>()   // 마지막 frame()에서 화면에 한 일

    init {
        CoroutineScope(context).launch(start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
    }

    fun show(content: @Composable () -> Unit) {
        edits.clear()
        composition.setContent(content)
        settle()
    }

    fun frame() {
        edits.clear()
        settle()
        Snapshot.sendApplyNotifications()
        settle()
        clock.sendFrame(time)
        time += 16_000_000
        settle()
    }

    fun click(label: String) {
        checkNotNull(root.find(label)) { "'$label'이(가) 화면에 없어요\n${text()}" }.onClick()
        frame()
    }

    fun text(): String = root.lines().joinToString("\n")

    /** 이렇게 끝나는 줄만 */
    fun lines(ending: String): List<String> = root.lines().filter { it.endsWith(ending) }

    fun close() {
        composition.dispose()
        recomposer.cancel()
        settle()
        job.cancel()
    }
}
