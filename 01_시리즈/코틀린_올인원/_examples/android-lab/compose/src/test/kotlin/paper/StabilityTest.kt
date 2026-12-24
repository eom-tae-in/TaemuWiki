package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.test.Test
import kotlin.test.assertEquals
import menu.Board
import menu.Draft
import menu.Menu
import menu.PromisedBoard
import phone.Coupon

// 노트: 59-09
class StabilityTest {
    private val ran = mutableListOf<String>()

    // region shows
    @Composable
    fun ShowMenu(menu: Menu) { ran += "Menu"; Text(menu.name) }

    @Composable
    fun ShowList(menus: List<Menu>) { ran += "List"; Text("${menus.size}개") }

    @Composable
    fun ShowCoupon(coupon: Coupon) { ran += "Coupon"; Text(coupon.name) }
    // endregion

    @Composable
    fun ShowBoard(board: Board) { ran += "Board"; Text(board.title) }

    @Composable
    fun ShowPromised(board: PromisedBoard) { ran += "PromisedBoard"; Text(board.title) }

    @Composable
    fun ShowDraft(draft: Draft) { ran += "Draft"; Text(draft.name) }

    // region again
    /** 부모를 한 번 더 실행했을 때, 자식 가운데 다시 실행된 것 */
    private fun ranAgain(parent: @Composable (turn: Int) -> Unit): String {
        paperTest { screen ->
            var turn by mutableStateOf(0)
            screen.show { parent(turn) }
            ran.clear()
            turn++
            screen.frame()
        }
        return ran.joinToString(" ")
    }
    // endregion

    // region fresh
    private fun latte() = Menu("라테", 4500)
    private fun menus() = listOf(latte())
    private fun coupon() = Coupon("첫 잔")
    private fun board() = Board("오늘", menus())
    // endregion

    // region equal-but-new
    @Test
    fun equalButNew() {
        assertEquals("", ranAgain { Text("$it"); ShowMenu(latte()) })
        assertEquals("", ranAgain { Text("$it"); ShowList(menus()) })
        assertEquals("Coupon", ranAgain { Text("$it"); ShowCoupon(coupon()) })
        assertEquals("Board", ranAgain { Text("$it"); ShowBoard(board()) })
    }
    // endregion

    // region same
    @Test
    fun theSameObject() {
        val coupon = coupon()
        val board = board()
        assertEquals("", ranAgain { Text("$it"); ShowCoupon(coupon) })
        assertEquals("", ranAgain { Text("$it"); ShowBoard(board) })
    }
    // endregion

    // region remembered
    @Test
    fun rememberKeepsTheObject() {
        val ran = ranAgain {
            Text("$it")
            ShowCoupon(remember { coupon() })
        }
        assertEquals("", ran)
    }
    // endregion

    @Test
    fun aPromiseComparesTheContents() {
        assertEquals("", ranAgain { Text("$it"); ShowPromised(PromisedBoard("오늘", menus())) })
    }

    // region loud
    /** equals가 불리면 기록하는 목록 */
    class LoudList(
        val menus: List<Menu>,
        val calls: MutableList<String>,
    ) : List<Menu> by menus {
        override fun hashCode() = menus.hashCode()
        override fun equals(other: Any?): Boolean {
            calls += "equals"
            return other is LoudList && menus == other.menus
        }
    }

    @Test
    fun aListIsComparedWithEquals() {
        val calls = mutableListOf<String>()
        fun freshList(): List<Menu> = LoudList(menus(), calls)

        assertEquals("", ranAgain { Text("$it"); ShowList(freshList()) })
        assertEquals(listOf("equals"), calls)
    }
    // endregion

    // region mutated
    @Test
    fun changingAVarIsNotNoticed() = paperTest { screen ->
        val draft = Draft("라테")
        var turn by mutableStateOf(0)
        screen.show { Text("$turn"); ShowDraft(draft) }

        draft.name = "모카"
        turn++
        screen.frame()
        assertEquals("1\n라테", screen.text())
    }
    // endregion

    // region lambda
    @Composable
    fun More(onClick: () -> Unit) { ran += "More"; Button("더", onClick) }

    @Test
    fun lambdasAreRemembered() {
        val coupon = Coupon("첫 잔")
        assertEquals("", ranAgain { Text("$it"); More { ran += coupon.name } })
    }
    // endregion

    // region opt-out
    @NonSkippableComposable
    @Composable
    fun Always(name: String) { ran += "Always"; Text(name) }

    @Test
    fun optingOut() {
        assertEquals("Always", ranAgain { Text("$it"); Always("라테") })
    }
    // endregion
}
