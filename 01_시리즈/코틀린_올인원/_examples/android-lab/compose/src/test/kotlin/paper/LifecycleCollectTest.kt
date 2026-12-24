package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import phone.Phone
import phone.Screen

@OptIn(ExperimentalCoroutinesApi::class)
class LifecycleCollectTest {
    private var asked = 0
    private val people = flow {
        while (true) {
            emit(10 - asked++)
            delay(1000)
        }
    }

    // region with-lifecycle
    @Composable
    fun QueueText(people: Flow<Int>) {
        val left by people.collectAsStateWithLifecycle(initialValue = null)
        Text(if (left == null) "묻는 중" else "앞에 ${left}명")
    }
    // endregion

    @Composable
    fun NaiveQueueText(people: Flow<Int>) {
        val left by people.collectAsState(initial = null)
        Text(if (left == null) "묻는 중" else "앞에 ${left}명")
    }

    private fun askedWhileAway(content: @Composable (Flow<Int>) -> Unit): Int {
        asked = 0
        paperTest { paper ->
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val phone = Phone(::Screen).apply { open() }
                paper.show {
                    CompositionLocalProvider(LocalLifecycleOwner provides phone.screen) { content(people) }
                }
                advanceTimeBy(2500)
                paper.frame()
                println("== " + paper.text())
                phone.leave()
                val before = asked
                advanceTimeBy(60_000)
                asked -= before
                phone.back()
            } finally {
                Dispatchers.resetMain()
            }
        }
        return asked
    }

    @Test
    fun onlyOneOfThemRests() {
        assertEquals(0, askedWhileAway { QueueText(it) })
        assertEquals(60, askedWhileAway { NaiveQueueText(it) })
    }
}
