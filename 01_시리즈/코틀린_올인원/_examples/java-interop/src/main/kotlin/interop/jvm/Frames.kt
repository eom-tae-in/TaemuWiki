// 노트: 40-01_JVM_기초
package interop.jvm

// region frames
class Cart(val owner: String)

fun checkout(): List<String> {
    val cart = Cart("하늘")
    return pay(cart)
}

fun pay(cart: Cart): List<String> =
    Throwable("${cart.owner}의 계산").stackTrace.take(2).map { it.methodName }

fun countDown(depth: Int): Int = if (depth == 0) 0 else 1 + countDown(depth - 1)
// endregion
