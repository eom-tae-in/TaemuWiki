// 노트: 10-03_타입_추론
package core.types

// region local
fun localInference(): String {
    val count = 3                      // Int
    val price = 4_500L                 // Long
    val total = count * price          // Long
    val label = "$count 개, $total 원"  // String
    val menus = listOf("라테", "차")     // List<String>
    val first = menus.first()          // String
    return "$label, $first"
}
// endregion

// region expected-type
fun expectedType(): List<Any> {
    val fromRight = 10                     // 오른쪽을 보고: Int
    val fromLeft: Long = 10                // 왼쪽을 보고: Long
    val emptyMenus: List<String> = emptyList()
    val longs = listOf<Long>(1, 2, 3)
    return listOf(fromRight + 1, fromLeft + 1, emptyMenus.size, longs.sum())
}
// endregion

// region lambda
fun lambdaInference(): List<Int> {
    val names = listOf("하나", "둘", "셋넷다섯")
    val lengths = names.map { it.length }              // it은 String, 결과는 List<Int>
    val toLength: (String) -> Int = { it.length }      // 선언한 함수 타입에서 it을 안다
    val explicit = { name: String -> name.length }     // 매개변수 타입을 적으면 (String) -> Int
    return lengths + toLength("넷넷넷넷") + explicit("다섯")
}
// endregion

// region builder
fun menuNames(includeTea: Boolean) = buildList {   // List<String>
    add("라테")
    if (includeTea) add("차")
}

fun stockByName() = buildMap {                     // Map<String, Int>
    put("라테", 3)
    put("차", 0)
}
// endregion

// region surprising
fun surprising(): List<Any> {
    val averages = listOf(1, 2.5)             // Int와 Double의 공통 상위 타입
    val doubles = listOf(1.0, 2.5)            // List<Double>
    val numbers: List<Number> = averages
    return listOf(numbers.sumOf { it.toDouble() }, doubles.sum())
}
// endregion

// region public-api
class MenuBoard(private val prices: Map<String, Int>) {
    fun names(): List<String> = prices.keys.sorted()

    fun priceOf(name: String): Int? = prices[name]
}
// endregion
