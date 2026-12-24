package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

// 노트: 59-06. ran은 어느 컴포저블이 몇 번 실행됐는지 세려고만 둔다. 앱에서는 이렇게 쓰지 않는다.
class RecomposeTest {
    private val ran = mutableListOf<String>()

    private fun ranNow(): String = ran.joinToString(" ").also { ran.clear() }

    // region order
    @Composable
    fun OrderScreen() {
        ran += "OrderScreen"
        var cups by remember { mutableStateOf(0) }
        var ice by remember { mutableStateOf(true) }
        Column {
            Title("태무 카페")
            Cups(cups)
            Ice(ice)
            Button("한 잔 더") { cups++ }
            Button("얼음") { ice = !ice }
        }
    }
    // endregion

    // region parts
    @Composable
    fun Title(name: String) {
        ran += "Title"
        Text(name)
    }

    @Composable
    fun Cups(count: Int) {
        ran += "Cups"
        Text("라테 ${count}잔")
    }

    @Composable
    fun Ice(on: Boolean) {
        ran += "Ice"
        Text(if (on) "얼음 넣음" else "얼음 뺌")
    }
    // endregion

    // region who-ran
    @Test
    fun onlyTheChangedPartsRunAgain() = paperTest { screen ->
        screen.show { OrderScreen() }
        assertEquals("OrderScreen Title Cups Ice", ranNow())

        screen.click("한 잔 더")
        assertEquals("OrderScreen Cups", ranNow())

        screen.click("얼음")
        assertEquals("OrderScreen Ice", ranNow())
    }
    // endregion

    // region lazy
    @Composable
    fun LazyOrderScreen() {
        ran += "LazyOrderScreen"
        var cups by remember { mutableStateOf(0) }
        Column {
            Title("태무 카페")
            LazyCups { cups }
            Button("한 잔 더") { cups++ }
        }
    }

    @Composable
    fun LazyCups(count: () -> Int) {
        ran += "LazyCups"
        Text("라테 ${count()}잔")
    }
    // endregion

    // region who-reads
    @Test
    fun theReaderRunsAgain() = paperTest { screen ->
        screen.show { LazyOrderScreen() }
        ranNow()

        screen.click("한 잔 더")
        assertEquals("LazyCups", ranNow())
        assertEquals("태무 카페\n라테 1잔\n[한 잔 더]", screen.text())
    }
    // endregion

    // region card
    @Test
    fun aCardIsItsOwnPiece() = paperTest { screen ->
        var cups by mutableStateOf(0)
        screen.show {
            ran += "바깥"
            Column { ran += "Column 안" }
            Card {
                ran += "Card 안"
                Text("${cups}잔")
            }
        }
        ranNow()

        cups++
        screen.frame()
        assertEquals("Card 안", ranNow())
    }
    // endregion

    // region batch
    @Test
    fun manyChangesOneFrame() = paperTest { screen ->
        var cups by mutableStateOf(0)
        screen.show { Cups(cups) }
        ranNow()

        repeat(100) { cups++ }
        screen.frame()
        assertEquals("Cups", ranNow())

        cups = 100
        screen.frame()
        assertEquals("", ranNow())
    }
    // endregion

    // region line
    @Composable
    fun Line(menu: String) {
        var cups by remember { mutableStateOf(0) }
        Text("$menu ${cups}잔")
        Button("$menu 더") { cups++ }
    }
    // endregion

    // region by-place
    @Test
    fun withoutAKeyTheNumberStaysInPlace() = paperTest { screen ->
        val menus = mutableStateListOf("라테", "모카")
        screen.show { Column { for (menu in menus) Line(menu) } }
        screen.click("라테 더")

        menus.add(0, "차")
        screen.frame()
        val cups = screen.lines("잔")
        assertEquals(listOf("차 1잔", "라테 0잔", "모카 0잔"), cups)
    }
    // endregion

    // region by-key
    @Test
    fun withAKeyTheNumberFollowsTheMenu() = paperTest { screen ->
        val menus = mutableStateListOf("라테", "모카")
        screen.show { Column { for (menu in menus) key(menu) { Line(menu) } } }
        screen.click("라테 더")

        menus.add(0, "차")
        screen.frame()
        val cups = screen.lines("잔")
        assertEquals(listOf("차 0잔", "라테 1잔", "모카 0잔"), cups)
    }
    // endregion

    // region leaves
    @Test
    fun leavingForgets() = paperTest { screen ->
        var open by mutableStateOf(true)
        screen.show { if (open) Line("라테") }
        screen.click("라테 더")
        assertEquals("라테 1잔\n[라테 더]", screen.text())

        open = false
        screen.frame()
        assertEquals("", screen.text())

        open = true
        screen.frame()
        assertEquals("라테 0잔\n[라테 더]", screen.text())
    }
    // endregion

    @Test
    fun recordForTheVisualization() {
        val record = buildString {
            fun PaperScreen.press(label: String) {
                click(label)
                appendLine("$label | ${ranNow()} | ${edits.joinToString(", ")}")
            }
            paperTest { screen ->
                appendLine("## value")
                screen.show { OrderScreen() }
                appendLine("처음 | ${ranNow()} | ${screen.edits.joinToString(", ")}")
                listOf("한 잔 더", "얼음").forEach { screen.press(it) }
            }
            paperTest { screen ->
                appendLine("## lambda")
                screen.show { LazyOrderScreen() }
                appendLine("처음 | ${ranNow()} | ${screen.edits.joinToString(", ")}")
                screen.press("한 잔 더")
            }
        }
        val golden = File("../../golden/compose-recomposition.txt")
        if (System.getenv("UPDATE_GOLDEN") == "1") golden.writeText(record)
        println(record.prependIndent("== "))
        assertEquals(golden.readText(), record)
    }
}
