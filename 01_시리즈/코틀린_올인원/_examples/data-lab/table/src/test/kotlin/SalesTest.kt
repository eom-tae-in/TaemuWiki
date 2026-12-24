package table

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.jetbrains.kotlinx.dataframe.DataFrame
import org.jetbrains.kotlinx.dataframe.api.convertTo
import org.jetbrains.kotlinx.dataframe.api.first
import org.jetbrains.kotlinx.dataframe.api.rows
import org.jetbrains.kotlinx.dataframe.exceptions.ExcessiveColumnsException
import org.jetbrains.kotlinx.dataframe.io.ColType
import org.jetbrains.kotlinx.dataframe.io.readCsvStr
import org.jetbrains.kotlinx.kandy.letsplot.export.toSVG

class SalesTest {
    private val sales = readSales(File("data/sales.csv"))

    @Test
    fun totalsSkipTheUnwrittenCups() {
        val totals = totalsByMenu(sales).rows().associate { it["menu"] to it["total"] }
        assertEquals(mapOf<Any?, Any?>("라떼" to 45_000, "홍차" to 9_000, "식혜" to 8_000), totals)
    }

    @Test
    fun aBranchWithoutSalesIsNull() {
        val sikhye = cupsByBranch(sales).rows().first { it["menu"] == "식혜" }
        assertEquals("{ 본점:2 }", sikhye["branch"].toString())
    }

    // region renamed
    private val renamed = """
        time,branch,menu,count,price
        09:10,본점,라떼,2,4500
    """.trimIndent()

    @Test
    fun aRenamedColumnBecomesNullsQuietly() {
        val sales = DataFrame.readCsvStr(renamed).convertTo<Sale>()
        assertEquals(null, sales.first().cups)
    }
    // endregion

    @Test
    fun extraColumnsAreRefused() {
        val file = File.createTempFile("sales", ".csv").apply { writeText(renamed); deleteOnExit() }
        val error = assertFailsWith<ExcessiveColumnsException> { readSales(file) }
        assertContains(error.message, "count")
    }

    // region leading-zero
    @Test
    fun phoneNumbersLoseTheirZero() {
        val csv = "phone\n01012345678"
        assertEquals(1012345678, DataFrame.readCsvStr(csv).first()["phone"])

        val asText = mapOf("phone" to ColType.String)
        val fixed = DataFrame.readCsvStr(csv, colTypes = asText)
        assertEquals("01012345678", fixed.first()["phone"])
    }
    // endregion

    // region chart
    @Test
    fun theChartNamesEveryMenu() {
        val svg = salesChart(sales).toSVG()
        for (text in listOf("오늘의 매출", "라떼", "홍차", "식혜")) assertContains(svg, text)
    }
    // endregion
}
