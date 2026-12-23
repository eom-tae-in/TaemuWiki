// 실습 정답: 컬렉션과 데이터 처리 (안내 실습_18_컬렉션과_데이터_처리, 해설 해설_18_컬렉션과_데이터_처리)
package exercise.collections

data class Order(val id: Int, val customer: String, val items: List<Item>, val paid: Boolean)

data class Item(val name: String, val count: Int, val price: Int)

fun paidItemNames(orders: List<Order>): List<String> =
    orders.filter { it.paid }.flatMap { it.items }.map { it.name }.distinct()

fun spentByCustomer(orders: List<Order>): Map<String, Int> = orders
    .filter { it.paid }
    .groupingBy { it.customer }
    .fold(0) { sum, order -> sum + order.items.sumOf { it.count * it.price } }

fun topCustomers(orders: List<Order>, limit: Int): List<String> = spentByCustomer(orders).entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .take(limit)
    .map { it.key }

fun allSettled(orders: List<Order>): Boolean = orders.isNotEmpty() && orders.all { it.paid }

class TagIndex {
    private val posts = mutableMapOf<String, MutableList<Int>>()

    fun add(postId: Int, tags: List<String>) {
        for (tag in tags) posts.getOrPut(tag) { mutableListOf() } += postId
    }

    fun postsOf(tag: String): List<Int> = posts[tag].orEmpty().toList()

    fun snapshot(): Map<String, List<Int>> = posts.mapValues { (_, ids) -> ids.toList() }
}

fun movingAverages(values: List<Int>, days: Int): List<Double> = values.windowed(days) { it.average() }

fun collatz(start: Long): Sequence<Long> = generateSequence(start) { number ->
    when {
        number == 1L -> null
        number % 2 == 0L -> number / 2
        else -> number * 3 + 1
    }
}

fun readConfig(text: String): Map<String, String> = text.lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
    .map { line -> line.substringBefore('=').trim() to line.substringAfter('=').trim() }
    .filter { (name, _) -> name.isNotEmpty() }
    .toMap()
