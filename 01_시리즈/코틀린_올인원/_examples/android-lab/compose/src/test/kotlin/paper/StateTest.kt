package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// 노트: 59-07
class StateTest {
    // region three
    @Composable
    fun PlainVariable() {
        var cups = 0
        Text("${cups}잔")
        Button("더") { cups++ }
    }

    @Composable
    fun StateWithoutRemember() {
        var cups by mutableStateOf(0)
        Text("${cups}잔")
        Button("더") { cups++ }
    }

    @Composable
    fun RememberedState() {
        var cups by remember { mutableStateOf(0) }
        Text("${cups}잔")
        Button("더") { cups++ }
    }
    // endregion

    private fun afterTwoClicks(content: @Composable () -> Unit): String {
        var shown = ""
        paperTest { screen ->
            screen.show(content)
            repeat(2) { screen.click("더") }
            shown = screen.text().lines().first()
        }
        return shown
    }

    // region two-clicks
    @Test
    fun onlyTheLastOneCounts() {
        assertEquals("0잔", afterTwoClicks { PlainVariable() })
        assertEquals("0잔", afterTwoClicks { StateWithoutRemember() })
        assertEquals("2잔", afterTwoClicks { RememberedState() })
    }
    // endregion

    // region owner
    @Composable
    fun Counter(menu: String, cups: Int, onMore: () -> Unit) {
        Text("$menu ${cups}잔")
        Button("$menu 더", onMore)
    }

    @Composable
    fun Cart() {
        var latte by remember { mutableIntStateOf(0) }
        var mocha by remember { mutableIntStateOf(0) }
        Column {
            Counter("라테", latte) { latte++ }
            Counter("모카", mocha) { if (mocha < 2) mocha++ }
            Text("모두 ${latte + mocha}잔")
        }
    }
    // endregion

    // region hoisted
    @Test
    fun theParentKnowsTheTotal() = paperTest { screen ->
        screen.show { Cart() }
        screen.click("라테 더")
        repeat(3) { screen.click("모카 더") }   // 모카는 두 잔까지

        assertEquals("모두 3잔", screen.text().lines().last())
    }
    // endregion

    // region mutable-list
    @Test
    fun anOrdinaryListTellsNobody() = paperTest { screen ->
        val ordinary = mutableListOf("라테")
        val watched = mutableStateListOf("라테")
        screen.show {
            Column {
                Text("보통 ${ordinary.size}")
                Text("지켜보는 ${watched.size}")
            }
        }

        ordinary += "모카"
        screen.frame()
        assertEquals("보통 1\n지켜보는 1", screen.text())

        watched += "모카"
        screen.frame()
        assertEquals("지켜보는 2", screen.text().lines().last())
    }
    // endregion

    // region rotate
    @Composable
    fun OrderForm() {
        var open by remember { mutableStateOf(false) }
        var name by rememberSaveable { mutableStateOf("") }
        Text("이름 '$name' ${if (open) "펼침" else "접힘"}")
        Button("이름 쓰기") { name = "태무" }
        Button("펼치기") { open = true }
    }
    // endregion

    // region registry
    private fun PaperScreen.showWith(registry: SaveableStateRegistry, content: @Composable () -> Unit) =
        show { CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content) }

    private fun bundle(saved: Map<String, List<Any?>>? = null) =
        SaveableStateRegistry(saved) { it is String || it is Int || it is List<*> || it is MutableState<*> }
    // endregion

    // region saved
    @Test
    fun rotatingKeepsOnlyTheSaveable() {
        val app = @Composable { OrderForm() }
        val firstBundle = bundle()
        var saved: Map<String, List<Any?>> = emptyMap()
        paperTest { screen ->
            screen.showWith(firstBundle, app)
            screen.click("이름 쓰기")
            screen.click("펼치기")
            assertEquals("이름 '태무' 펼침", screen.text().lines().first())
            saved = firstBundle.performSave()
        }
        paperTest { newScreen ->
            newScreen.showWith(bundle(saved), app)
            assertEquals("이름 '태무' 접힘", newScreen.text().lines().first())
        }
    }
    // endregion

    // region cannot-save
    class Order(val menu: String, val cups: Int)

    @Test
    fun anOrdinaryClassCannotBeSaved() {
        val error = assertFailsWith<IllegalArgumentException> {
            paperTest { screen ->
                screen.showWith(bundle()) {
                    val order = rememberSaveable { Order("라테", 2) }
                    Text(order.menu)
                }
            }
        }
        println("== " + error.message)
    }
    // endregion

    // region saver
    private val orderSaver = listSaver<Order, Any>(
        save = { listOf(it.menu, it.cups) },
        restore = { Order(it[0] as String, it[1] as Int) },
    )
    // endregion

    @Test
    fun aSaverTranslates() {
        val bundle = bundle()
        paperTest { screen ->
            screen.showWith(bundle) {
                val order = rememberSaveable(saver = orderSaver) { Order("라테", 2) }
                Text(order.menu)
            }
            println("== " + bundle.performSave().entries.map { it.key to it.value })
        }
    }

    // region holder
    class CartState {
        var latte by mutableIntStateOf(0)
            private set
        val total get() = latte * 4500

        fun more() { if (latte < 10) latte++ }
    }

    @Composable
    fun CartScreen(cart: CartState = remember { CartState() }) {
        Counter("라테", cart.latte, cart::more)
        Text("${cart.total}원")
    }
    // endregion

    @Test
    fun aHolderCanBeTestedAlone() {
        val cart = CartState()
        repeat(12) { cart.more() }
        assertEquals(45000, cart.total)

        paperTest { screen ->
            screen.show { CartScreen(cart) }
            assertEquals("라테 10잔\n[라테 더]\n45000원", screen.text())
        }
    }
}
