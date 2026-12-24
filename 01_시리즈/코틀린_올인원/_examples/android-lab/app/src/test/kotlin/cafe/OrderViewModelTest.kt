package cafe

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

// region fake
/** 답을 우리가 정하는 계산대. 받은 주문을 적어 둔다. */
class FakeCashier : Cashier {
    val received = mutableListOf<Int>()
    val answer = CompletableDeferred<Int>()

    override suspend fun order(cups: Int): Int {
        received += cups
        return answer.await()
    }
}
// endregion

// 노트: 59-15
@OptIn(ExperimentalCoroutinesApi::class)
class OrderViewModelTest {
    // region missing-main
    @Test
    fun withoutMainItRunsOnAnotherThread() = runTest {
        val thread = CompletableDeferred<String>()
        val viewModel = OrderViewModel {
            thread.complete(Thread.currentThread().name)
            11
        }
        viewModel.addCup()
        viewModel.order()

        assertContains(thread.await(), "DefaultDispatcher-worker")
    }
    // endregion

    // region too-early
    @Test
    fun puttingMainBackTooEarlyFails() {
        val error = assertFails {
            runTest {
                Dispatchers.setMain(StandardTestDispatcher(testScheduler))
                val viewModel = OrderViewModel { delay(1000); 11 }
                viewModel.addCup()
                viewModel.order()
                runCurrent()
                Dispatchers.resetMain()   // 주문이 아직 안 끝났어요
            }
        }
        assertContains(error.cause!!.message!!, "after Dispatchers.resetMain()")
    }
    // endregion

    // region steps
    @Test
    fun theOrderShowsEachStep() = mainTest {
        val cashier = FakeCashier()
        val viewModel = OrderViewModel(cashier)
        viewModel.addCup()

        viewModel.order()
        runCurrent()
        val waiting = viewModel.uiState.value
        assertEquals(OrderUiState(cups = 1, sending = true), waiting)

        cashier.answer.complete(11)
        runCurrent()
        val done = viewModel.uiState.value
        assertEquals(OrderUiState(message = "대기 번호 11"), done)
        assertEquals(listOf(1), cashier.received)
    }
    // endregion

    // region failure
    @Test
    fun aBrokenLineKeepsTheCups() = mainTest {
        val cashier = FakeCashier()
        cashier.answer.completeExceptionally(IOException())
        val viewModel = OrderViewModel(cashier)
        viewModel.addCup()
        viewModel.order()
        runCurrent()

        val failed = viewModel.uiState.value
        assertEquals(OrderUiState(cups = 1, message = "연결이 끊겼어요"), failed)
    }
    // endregion

    // region nobody-watching
    @Test
    fun nothingComesWhenNobodyWatches() = mainTest {
        val menus = flowOf(listOf("라테"))
        val viewModel = MenuViewModel(menus, SavedStateHandle())
        runCurrent()
        assertEquals(MenuUiState.Loading, viewModel.uiState.value)

        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(MenuUiState.Ready(listOf("라테")), viewModel.uiState.value)
    }
    // endregion

    // region turbine
    @Test
    fun turbineTakesThemOneByOne() = mainTest {
        val menus = flowOf(listOf("라테", "모카"))
        val viewModel = MenuViewModel(menus, SavedStateHandle())

        viewModel.uiState.test {
            assertEquals(MenuUiState.Loading, awaitItem())
            assertEquals(MenuUiState.Ready(listOf("라테", "모카")), awaitItem())

            viewModel.search("모")
            assertEquals(MenuUiState.Ready(listOf("모카")), awaitItem())
        }
    }
    // endregion
}
