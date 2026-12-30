package phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenScopeTest {
    private val main = StandardTestDispatcher()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(main)

    @AfterTest
    fun restoreMain() = Dispatchers.resetMain()

    // region two-scopes
    class PayScreen : Screen() {
        val pay get() = ViewModelProvider.create(this)[PayViewModel::class]
    }

    class PayViewModel : ViewModel() {
        var result = "묻는 중"

        fun start() = viewModelScope.launch {
            delay(3000)
            result = "결제했어요"
        }
    }
    // endregion

    // region rotate
    @Test
    fun rotatingCancelsTheScreenButNotTheViewModel() = runTest(main) {
        val phone = Phone(::PayScreen).apply { open() }
        val onScreen = phone.screen.lifecycleScope.launch { delay(3000) }
        val inViewModel = phone.screen.pay.start()

        advanceTimeBy(1000)
        phone.rotate()
        advanceTimeBy(2001)

        assertTrue(onScreen.isCancelled)
        assertFalse(inViewModel.isCancelled)
        assertEquals("결제했어요", phone.screen.pay.result)
    }
    // endregion

    // region back
    @Test
    fun goingBackCancelsBoth() = runTest(main) {
        val phone = Phone(::PayScreen).apply { open() }
        val inViewModel = phone.screen.pay.start()
        runCurrent()

        phone.back()

        assertTrue(inViewModel.isCancelled)
    }
    // endregion

    // region leave
    @Test
    fun leavingCancelsNothing() = runTest(main) {
        val phone = Phone(::PayScreen).apply { open() }
        val onScreen = phone.screen.lifecycleScope.launch { awaitCancellation() }
        runCurrent()

        phone.leave()

        assertTrue(onScreen.isActive)
        phone.back()
    }
    // endregion

    // region too-late
    @Test
    fun aDestroyedScreenStartsNothing() = runTest(main) {
        val phone = Phone(::PayScreen).apply { open() }
        val old = phone.screen
        phone.rotate()

        var ran = false
        old.lifecycleScope.launch { ran = true }
        runCurrent()

        assertFalse(ran)
        phone.back()
    }
    // endregion

    // region store
    class OrderStore(private val appScope: CoroutineScope) {
        val sent = mutableListOf<String>()

        suspend fun send(menu: String) = appScope.launch {
            delay(1000)
            sent += menu
        }.join()
    }
    // endregion

    // region outside
    @Test
    fun workThatMustFinishLivesInTheAppScope() = runTest(main) {
        val store = OrderStore(CoroutineScope(SupervisorJob() + main))
        val phone = Phone(::PayScreen).apply { open() }
        phone.screen.lifecycleScope.launch { store.send("라테") }
        runCurrent()

        phone.back()
        advanceTimeBy(1001)

        assertEquals(listOf("라테"), store.sent)
    }
    // endregion

    // region injected
    class QuietViewModel(scope: CoroutineScope) : ViewModel(scope) {
        var ready = false
        init { viewModelScope.launch { delay(500); ready = true } }
    }

    @Test
    fun aScopeCanBePassedIn() = runTest {
        val viewModel = QuietViewModel(TestScope(testScheduler))
        advanceTimeBy(501)
        assertTrue(viewModel.ready)
    }
    // endregion
}
