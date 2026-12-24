import kotlinx.coroutines.runBlocking

// region run
fun main() = runBlocking {
    val totals = dailyTotals(sampleSales)
    println("[JVM] ${toJson(totals)}")
    println("[JVM] 데이터베이스에 ${saveToDatabase(totals)}줄")
}
// endregion
