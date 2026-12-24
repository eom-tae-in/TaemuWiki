package cafe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import paper.PaperScreen
import phone.Phone
import phone.Screen

// 노트: 59-11
@OptIn(ExperimentalCoroutinesApi::class)
class OrderFlowTest {
    private var orders = 0
    private val slowCashier = Cashier { delay(1000); 11 + orders++ }

    private fun Phone<Screen>.viewModel(cashier: Cashier = slowCashier): OrderViewModel {
        val factory = viewModelFactory { initializer { OrderViewModel(cashier) } }
        return ViewModelProvider.create(screen, factory)[OrderViewModel::class]
    }

    private fun TestScope.paperOf(phone: Phone<Screen>, viewModel: OrderViewModel) =
        PaperScreen(this) { runCurrent() }.apply {
            show {
                CompositionLocalProvider(LocalLifecycleOwner provides phone.screen) { OrderRoute(viewModel) }
            }
        }

    // region loop
    @Test
    fun aClickGoesUpAndAStateComesDown() = mainTest {
        val phone = Phone(::Screen).apply { open() }
        val paper = paperOf(phone, phone.viewModel())
        assertEquals("라테 0잔\n[한 잔 더]", paper.text())

        paper.click("한 잔 더")
        assertEquals("라테 1잔\n[한 잔 더]\n[주문]", paper.text())

        paper.click("주문")
        assertEquals("라테 1잔\n[한 잔 더]\n보내는 중", paper.text())

        advanceTimeBy(1001)
        paper.frame()
        assertEquals("라테 0잔\n[한 잔 더]\n[대기 번호 11]", paper.text())
        paper.close()
    }
    // endregion

    // region rotate
    @Test
    fun theOrderSurvivesARotation() = mainTest {
        val phone = Phone(::Screen).apply { open() }
        phone.viewModel().run { addCup(); order() }
        advanceTimeBy(500)

        phone.rotate()
        advanceTimeBy(501)

        assertEquals("대기 번호 11", phone.viewModel().uiState.value.message)
    }
    // endregion

    // region twice
    @Test
    fun aDoubleClickOrdersOnce() = mainTest {
        val viewModel = OrderViewModel(slowCashier)
        viewModel.addCup()
        viewModel.order()
        viewModel.order()

        advanceTimeBy(2001)
        assertEquals(1, orders)
    }
    // endregion

    // region offline
    @Test
    fun aFailureKeepsTheCups() = mainTest {
        val viewModel = OrderViewModel { throw IOException("offline") }
        repeat(3) { viewModel.addCup() }
        viewModel.order()
        runCurrent()
        val failed = viewModel.uiState.value
        assertEquals(OrderUiState(cups = 3, message = "연결이 끊겼어요"), failed)

        viewModel.messageShown()
        assertEquals(OrderUiState(cups = 3), viewModel.uiState.value)
    }
    // endregion
}
