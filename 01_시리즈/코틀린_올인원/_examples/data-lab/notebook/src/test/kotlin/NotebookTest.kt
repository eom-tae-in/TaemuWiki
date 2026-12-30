package notebook

import javax.script.ScriptException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NotebookTest {
    // region remembers
    @Test
    fun laterCellsSeeEarlierCells() {
        val notebook = Notebook()
        notebook.run("val price = 4500")
        notebook.run("val cups = 2")
        assertEquals(9000, notebook.run("price * cups"))
    }
    // endregion

    // region order
    private val opening = "var stock = 10"
    private val selling = "stock -= 3"
    private val showing = "stock"

    @Test
    fun theAnswerDependsOnWhatIPressed() {
        val afternoon = Notebook()
        listOf(opening, selling, selling, showing).forEach(afternoon::run)
        assertEquals(4, afternoon.run(showing))

        val fromTheTop = Notebook()
        listOf(opening, selling).forEach(fromTheTop::run)
        assertEquals(7, fromTheTop.run(showing))
    }
    // endregion

    // region old-function
    @Test
    fun anOldCellKeepsTheOldFunction() {
        val notebook = Notebook()
        notebook.run("fun discount(price: Int) = price * 90 / 100")
        notebook.run("fun receipt(price: Int) = \"\${discount(price)}원\"")
        notebook.run("fun discount(price: Int) = price * 80 / 100")

        assertEquals(8000, notebook.run("discount(10_000)"))
        assertEquals("9000원", notebook.run("receipt(10_000)"))
    }
    // endregion

    // region same-name
    @Test
    fun theSameClassTwiceIsTwoClasses() {
        val notebook = Notebook()
        notebook.run("class Sale(val cups: Int)")
        notebook.run("val today: Any = Sale(2)")
        notebook.run("class Sale(val cups: Int)")   // 같은 칸을 한 번 더 돌렸다
        val error = assertFailsWith<ScriptException> { notebook.run("today as Sale") }
        assertContains(error.message!!, "Sale cannot be cast to class")
    }
    // endregion

    // region half-done
    @Test
    fun aCellThatFailsHalfwayLeavesItsMark() {
        val notebook = Notebook()
        notebook.run("var stock = 10")
        val halfway = "stock = 0; error(\"멈춤\")"
        assertFailsWith<ScriptException> { notebook.run(halfway) }
        assertEquals(0, notebook.run("stock"))
    }

    @Test
    fun aCellThatDoesNotCompileLeavesNothing() {
        val notebook = Notebook()
        notebook.run("var stock = 10")
        val wrongType = "stock = 0; val n: Int = \"글자\""
        assertFailsWith<ScriptException> { notebook.run(wrongType) }
        assertEquals(10, notebook.run("stock"))
    }
    // endregion
}
