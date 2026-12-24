import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// region rules
data class Sale(val day: String, val amount: Int)

suspend fun dailyTotals(sales: Flow<Sale>): Map<String, Int> =
    sales.toList()
        .groupBy(Sale::day)
        .mapValues { (_, oneDay) -> oneDay.sumOf(Sale::amount) }

fun toJson(totals: Map<String, Int>): String =
    buildJsonObject {
        totals.forEach { (day, total) -> put(day, total) }
    }.toString()
// endregion

val sampleSales = flowOf(Sale("12-24", 4_500), Sale("12-24", 12_000), Sale("12-25", 3_800))
