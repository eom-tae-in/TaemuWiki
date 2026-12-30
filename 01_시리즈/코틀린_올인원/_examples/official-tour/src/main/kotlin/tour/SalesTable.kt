package tour

import org.jetbrains.kotlinx.dataframe.api.add
import org.jetbrains.kotlinx.dataframe.api.aggregate
import org.jetbrains.kotlinx.dataframe.api.dataFrameOf
import org.jetbrains.kotlinx.dataframe.api.filter
import org.jetbrains.kotlinx.dataframe.api.groupBy
import org.jetbrains.kotlinx.dataframe.api.print
import org.jetbrains.kotlinx.dataframe.api.sortByDesc
import org.jetbrains.kotlinx.dataframe.api.sum

// region table
fun totalsByMenu() = dataFrameOf(
    "menu" to listOf("라떼", "식혜", "라떼", "차"),
    "price" to listOf(5000, 4000, 5000, 3000),
    "count" to listOf(2, 1, 1, 0),
)
    .filter { count > 0 }
    .add("amount") { price * count }
    .groupBy { menu }
    .aggregate { sum { amount } into "total" }
    .sortByDesc { total }
// endregion

fun main() = totalsByMenu().print()
