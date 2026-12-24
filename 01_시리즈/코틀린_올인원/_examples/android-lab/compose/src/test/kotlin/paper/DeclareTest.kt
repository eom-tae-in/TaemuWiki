package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.test.Test
import kotlin.test.assertEquals

// 노트: 59-05
class DeclareTest {
    // region imperative
    class Label(var text: String)

    class OrderPage {
        val cups = Label("라테 0잔")
        val total = Label("0원")
        val notice = Label("골라 주세요")
        private var count = 0

        fun addOne() {
            count++
            cups.text = "라테 ${count}잔"
            total.text = "${count * 4500}원"
        }
    }
    // endregion

    // region forgot
    @Test
    fun oneLabelWasForgotten() {
        val page = OrderPage()
        page.addOne()

        assertEquals("라테 1잔", page.cups.text)
        assertEquals("4500원", page.total.text)
        assertEquals("골라 주세요", page.notice.text)   // 그대로예요
    }
    // endregion

    // region declarative
    @Composable
    fun Order(count: Int) {
        Column {
            Text("라테 ${count}잔")
            Text("${count * 4500}원")
            if (count == 0) Text("골라 주세요")
        }
    }
    // endregion

    // region describe
    @Test
    fun theScreenFollowsTheNumber() = paperTest { screen ->
        var count by mutableStateOf(0)
        screen.show { Order(count) }
        assertEquals("라테 0잔\n0원\n골라 주세요", screen.text())

        count = 1
        screen.frame()
        assertEquals("라테 1잔\n4500원", screen.text())
    }
    // endregion

    // region edits
    @Test
    fun onlyTheDifferenceIsApplied() = paperTest { screen ->
        var count by mutableStateOf(1)
        screen.show { Order(count) }

        count = 2
        screen.frame()
        println(screen.edits.joinToString("\n") { "== $it" })
        assertEquals(
            listOf("고치기 라테 1잔 → 라테 2잔", "고치기 4500원 → 9000원"),
            screen.edits,
        )

        count = 0
        screen.frame()
        println(screen.edits.joinToString("\n") { "== $it" })
        assertEquals("넣기 골라 주세요", screen.edits.last())
    }
    // endregion

    // region list
    @Composable
    fun MenuBoard(menus: Map<String, Int>, soldOut: Set<String>) {
        Column {
            for ((name, price) in menus) {
                val right = if (name in soldOut) "품절" else "${price}원"
                Text("$name $right")
            }
        }
    }
    // endregion

    @Test
    fun aListIsAForLoop() = paperTest { screen ->
        screen.show { MenuBoard(mapOf("라테" to 4500, "모카" to 5000), setOf("모카")) }
        assertEquals("라테 4500원\n모카 품절", screen.text())
    }
}
