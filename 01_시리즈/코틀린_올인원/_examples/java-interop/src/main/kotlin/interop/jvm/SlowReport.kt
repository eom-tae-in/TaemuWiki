// 노트: 40-08_JVM_성능_분석과_벤치마크
package interop.jvm

// region slow
fun readOrders(count: Int): List<String> = List(count) { "손님${it % 20_000}" }

fun uniqueCustomers(orders: List<String>): List<String> {
    val seen = mutableListOf<String>()
    for (customer in orders) if (customer !in seen) seen += customer
    return seen
}

fun writeReport(customers: List<String>): String {
    var text = ""
    for (customer in customers) text += "$customer\n"
    return text
}
// endregion

// region fast
fun uniqueCustomersFast(orders: List<String>): List<String> = orders.distinct()

fun writeReportFast(customers: List<String>): String = buildString {
    for (customer in customers) append(customer).append('\n')
}
// endregion

fun main(args: Array<String>) {
    val orders = readOrders(60_000)
    val start = System.nanoTime()
    val text = if ("fast" in args) writeReportFast(uniqueCustomersFast(orders)) else writeReport(uniqueCustomers(orders))
    println("글자 ${text.length}개, ${(System.nanoTime() - start) / 1_000_000}ms")
}
