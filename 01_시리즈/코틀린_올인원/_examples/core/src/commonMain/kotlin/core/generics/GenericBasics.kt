// 노트: 15-02_제네릭_클래스와_함수
package core.generics

// region function
fun <T> middle(items: List<T>): T = items[items.size / 2]

fun middleExamples(): Pair<String, Int> {
    val word = middle(listOf("가", "나", "다"))
    val number = middle<Int>(listOf(1, 2, 3))
    return word to number + 1
}
// endregion

// region class-with-two
class Labeled<K, V>(val label: K, val content: V) {
    fun <R> convert(change: (V) -> R): Labeled<K, R> = Labeled(label, change(content))
}

fun labeledExample(): Labeled<String, Int> = Labeled("인사", "안녕하세요").convert { it.length }
// endregion

// region upper-bound
fun <T : Comparable<T>> largest(items: List<T>): T? {
    var best = items.firstOrNull() ?: return null
    for (item in items) {
        if (item > best) best = item
    }
    return best
}
// endregion

// region where
interface Named {
    val name: String
}

interface Priced {
    val price: Int
}

data class Coffee(override val name: String, override val price: Int) : Named, Priced

fun <T> cheapestName(items: List<T>): String? where T : Named, T : Priced =
    items.minByOrNull { it.price }?.name
// endregion

// region keeps-type
fun <T : Priced> affordable(items: List<T>, budget: Int): List<T> = items.filter { it.price <= budget }

fun affordableNames(): List<String> {
    val menu = listOf(Coffee("라테", 4_500), Coffee("모카", 5_500))
    return affordable(menu, budget = 5_000).map { it.name }
}
// endregion

// region nullable
fun <T> describe(value: T): String = value?.toString() ?: "없음"

fun <T : Any> describeSafely(value: T): String = value.toString()

fun <T> orDefault(value: T, default: T & Any): T & Any = value ?: default
// endregion

// region infer-from-expected
fun inferExamples(): Int {
    val fromArgument = mutableListOf(1, 2)
    val fromExpected: MutableList<String> = mutableListOf()
    val written = mutableListOf<Double>()
    fromExpected += "가"
    written += 0.5
    return fromArgument.size + fromExpected.size + written.size
}
// endregion

// region underscore
fun <K, V> entry(key: K, value: V): Labeled<K, V> = Labeled(key, value)

val longKey: Labeled<Long, String> = entry<Long, _>(1, "첫째")
// endregion
