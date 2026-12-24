package phone

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenFlowTest {
    private val main = StandardTestDispatcher()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(main)

    @AfterTest
    fun restoreMain() = Dispatchers.resetMain()

    // region queue
    // 1초마다 앞에 남은 사람 수를 묻는다
    class Queue {
        var asked = 0
        var opened = 0
        val people = flow {
            opened++
            while (true) {
                emit(10 - asked++)
                delay(1000)
            }
        }
    }
    // endregion

    // region naive
    @Test
    fun collectingInTheScopeGoesOnBehind() = runTest(main) {
        val queue = Queue()
        val phone = Phone(::Screen).apply { open() }
        phone.screen.lifecycleScope.launch { queue.people.collect { } }

        advanceTimeBy(2500)
        phone.leave()
        advanceTimeBy(60_000)

        assertEquals(63, queue.asked)
        phone.back()
    }
    // endregion

    // region repeat
    @Test
    fun repeatOnLifecycleRestsBehind() = runTest(main) {
        val queue = Queue()
        val phone = Phone(::Screen).apply { open() }
        phone.screen.lifecycleScope.launch {
            phone.screen.repeatOnLifecycle(Lifecycle.State.STARTED) {
                queue.people.collect { }
            }
        }
        advanceTimeBy(2500)
        phone.leave()
        advanceTimeBy(60_000)
        assertEquals(3, queue.asked)

        phone.comeBack()
        advanceTimeBy(500)
        assertEquals(2, queue.opened)
        phone.back()
    }
    // endregion

    // region view-model
    class QueueViewModel(private val queue: Queue) : ViewModel() {
        val people = queue.people.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )
    }
    // endregion

    class QueueScreen(private val queue: Queue) : Screen() {
        private val factory = androidx.lifecycle.viewmodel.viewModelFactory {
            addInitializer(QueueViewModel::class) { QueueViewModel(queue) }
        }
        val seen = mutableListOf<Int?>()

        override fun onCreate(saved: Map<String, String>?) {
            val viewModel = ViewModelProvider.create(this, factory)[QueueViewModel::class]
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.people.collect { seen += it }
                }
            }
        }
    }

    // region rotate
    @Test
    fun rotatingKeepsTheUpstreamOpen() = runTest(main) {
        val queue = Queue()
        val phone = Phone { QueueScreen(queue) }.apply { open() }
        advanceTimeBy(2500)

        phone.rotate()
        advanceTimeBy(100)

        assertEquals(1, queue.opened)
        assertEquals(listOf<Int?>(8), phone.screen.seen)
        phone.back()
    }
    // endregion

    // region long-leave
    @Test
    fun aLongLeaveClosesTheUpstream() = runTest(main) {
        val queue = Queue()
        val phone = Phone { QueueScreen(queue) }.apply { open() }
        advanceTimeBy(2500)

        phone.leave()
        advanceTimeBy(60_000)
        assertEquals(8, queue.asked)

        phone.comeBack()
        advanceTimeBy(100)
        assertEquals(2, queue.opened)
        phone.back()
    }
    // endregion
}
