package phone

import androidx.lifecycle.Lifecycle.State
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

class ScreenLifeTest {
    // region order
    @Test
    fun eventsComeInOrder() {
        val log = mutableListOf<String>()
        val phone = Phone {
            Screen().apply {
                lifecycle.addObserver(LifecycleEventObserver { owner, event ->
                    log += "${event.name} ${owner.lifecycle.currentState}"
                })
            }
        }
        phone.open()
        phone.leave()
        phone.comeBack()
        phone.back()
        println(log.joinToString("\n") { "== $it" })
        assertEquals("ON_DESTROY DESTROYED", log.last())
        assertEquals(State.DESTROYED, phone.screen.lifecycle.currentState)
    }
    // endregion

    // region order-screen
    class OrderScreen : Screen() {
        var cups = 0                       // 화면 객체에 둔 값
        var memo = ""                      // 저장해 둘 값
        val order get() = ViewModelProvider.create(this)[OrderViewModel::class]

        override fun onCreate(saved: Map<String, String>?) {
            memo = saved?.get("memo").orEmpty()
        }

        override fun onSave() = mapOf("memo" to memo)
    }

    class OrderViewModel : ViewModel() {
        var menu = "라테"
    }
    // endregion

    // region rotate
    @Test
    fun rotatingMakesANewScreen() {
        val phone = Phone(::OrderScreen).apply { open() }
        val before = phone.screen.apply {
            cups = 2
            memo = "덜 뜨겁게"
            order.menu = "모카"
        }

        phone.rotate()

        assertNotSame(before, phone.screen)
        assertEquals(0, phone.screen.cups)
        assertEquals("덜 뜨겁게", phone.screen.memo)
        assertEquals("모카", phone.screen.order.menu)
    }
    // endregion

    // region killed
    @Test
    fun aKilledProcessKeepsOnlySavedValues() {
        val phone = Phone(::OrderScreen).apply { open() }
        val before = phone.screen.apply {
            memo = "덜 뜨겁게"
            order.menu = "모카"
        }

        phone.leave()
        phone.killProcess()
        phone.open()

        assertEquals("덜 뜨겁게", phone.screen.memo)
        assertEquals("라테", phone.screen.order.menu)
        assertEquals(State.CREATED, before.lifecycle.currentState)
    }
    // endregion

    @Test
    fun goingBackForgetsEverything() {
        val phone = Phone(::OrderScreen).apply { open() }
        phone.screen.memo = "덜 뜨겁게"
        phone.back()
        phone.open()
        assertEquals("", phone.screen.memo)
    }
}
