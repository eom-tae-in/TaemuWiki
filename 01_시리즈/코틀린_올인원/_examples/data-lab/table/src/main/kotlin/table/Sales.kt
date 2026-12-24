// 노트: 61-02_DataFrame과_Kandy
package table

import java.io.File
import kotlinx.datetime.LocalTime
import org.jetbrains.kotlinx.dataframe.DataFrame
import org.jetbrains.kotlinx.dataframe.annotations.DataSchema
import org.jetbrains.kotlinx.dataframe.api.ExcessiveColumns
import org.jetbrains.kotlinx.dataframe.api.add
import org.jetbrains.kotlinx.dataframe.api.aggregate
import org.jetbrains.kotlinx.dataframe.api.cast
import org.jetbrains.kotlinx.dataframe.api.convertTo
import org.jetbrains.kotlinx.dataframe.api.dropNulls
import org.jetbrains.kotlinx.dataframe.api.groupBy
import org.jetbrains.kotlinx.dataframe.api.into
import org.jetbrains.kotlinx.dataframe.api.pivot
import org.jetbrains.kotlinx.dataframe.api.print
import org.jetbrains.kotlinx.dataframe.api.sortByDesc
import org.jetbrains.kotlinx.dataframe.api.sum
import org.jetbrains.kotlinx.dataframe.io.readCsv
import org.jetbrains.kotlinx.kandy.dsl.plot
import org.jetbrains.kotlinx.kandy.letsplot.export.save
import org.jetbrains.kotlinx.kandy.letsplot.feature.layout
import org.jetbrains.kotlinx.kandy.letsplot.layers.bars
import org.jetbrains.kotlinx.kandy.util.color.Color

// region schema
/** 파일의 한 줄. 아직 안 적은 잔 수는 null이다 */
@DataSchema
data class Sale(
    val time: LocalTime,
    val branch: String,
    val menu: String,
    val cups: Int?,
    val price: Int,
)
// endregion

// region read
fun readSales(file: File): DataFrame<Sale> =
    DataFrame.readCsv(file).convertTo<Sale>(ExcessiveColumns.Fail)
// endregion

// region totals
@DataSchema
data class MenuTotal(val menu: String, val total: Int)

fun totalsByMenu(sales: DataFrame<Sale>): DataFrame<MenuTotal> = sales
    .dropNulls { cups }
    .add("amount") { price * cups }
    .groupBy { menu }
    .aggregate { sum { amount } into "total" }
    .sortByDesc { total }
    .cast<MenuTotal>()
// endregion

// region pivot
fun cupsByBranch(sales: DataFrame<Sale>) = sales
    .dropNulls { cups }
    .pivot { branch }.groupBy { menu }.sum { cups }
// endregion

// region chart
fun salesChart(sales: DataFrame<Sale>) = plot(totalsByMenu(sales)) {
    bars {
        x(menu) { axis.name = "메뉴" }
        y(total) { axis.name = "매출(원)" }
    }
    layout.title = "오늘의 매출"
    layout.style { plotCanvas.background { fillColor = Color.WHITE } }
}
// endregion

fun main() {
    val sales = readSales(File("data/sales.csv"))
    totalsByMenu(sales).print()
    cupsByBranch(sales).print()
    println(salesChart(sales).save("sales.svg", path = "build"))
}
