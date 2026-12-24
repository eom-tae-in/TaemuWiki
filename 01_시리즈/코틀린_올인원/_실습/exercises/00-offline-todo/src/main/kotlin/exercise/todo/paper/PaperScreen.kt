package exercise.todo.paper

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// 화면 한 장이에요. frame()을 부를 때마다 바뀐 곳을 다시 그려요. 고치지 않아도 돼요.
class PaperScreen(scope: CoroutineScope, private val settle: () -> Unit) {
    private val root = Node("root")
    private val clock = BroadcastFrameClock()
    private val job = Job(scope.coroutineContext[Job])
    private val context = scope.coroutineContext + job + clock
    private val recomposer = Recomposer(context)
    private val composition = Composition(NodeApplier(root), recomposer)
    private var time = 0L

    init {
        CoroutineScope(context).launch(start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
    }

    fun show(content: @Composable () -> Unit) {
        composition.setContent(content)
        settle()
    }

    fun frame() {
        settle()
        Snapshot.sendApplyNotifications()
        settle()
        clock.sendFrame(time)
        time += 16_000_000
        settle()
    }

    fun click(label: String) {
        checkNotNull(root.find("button", label)) { "'$label' 버튼이 화면에 없어요\n${text()}" }.onClick()
        frame()
    }

    fun type(text: String) {
        checkNotNull(root.findField()) { "글을 적을 칸이 화면에 없어요\n${text()}" }.onType(text)
        frame()
    }

    fun text(): String = root.lines().joinToString("\n")

    fun close() {
        composition.dispose()
        recomposer.cancel()
        settle()
        job.cancel()
    }
}
