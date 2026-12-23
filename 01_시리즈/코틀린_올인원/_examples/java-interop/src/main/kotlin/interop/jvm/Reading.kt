// 노트: 40-02_JVM_바이트코드_읽기
package interop.jvm

// region greet
fun greet(name: String): String = "안녕, $name"
// endregion

// region sum-to
fun sumTo(limit: Int): Int {
    var sum = 0
    for (number in 1..limit) sum += number
    return sum
}
// endregion

// region length-of
fun lengthOf(name: String?): Int = name?.length ?: 0
// endregion
