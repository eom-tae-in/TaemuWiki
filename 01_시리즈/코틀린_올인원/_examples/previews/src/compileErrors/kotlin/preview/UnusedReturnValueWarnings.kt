// 노트: 23-05_미사용_반환값_검사기
package preview.unused.errors

@MustUseReturnValues
class Cart(val items: List<String> = emptyList()) {
    fun add(item: String): Cart = Cart(items + item)

    @IgnorableReturnValue
    fun print(): Int = items.size.also(::println)
}

// region lost
fun lost(cart: Cart, names: MutableList<String>) {
    cart.add("귤") // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)
    names.sorted() // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)
    "kotlin".uppercase() // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)

    cart.print()
    names.add("배")
    names.sort()
}
// endregion

// region unmarked
fun discount(price: Int): Int = price * 9 / 10

fun checkout() {
    discount(4500)
}
// endregion

// region branches
fun branches(name: String?) {
    if (name != null) name.trim() else "손님".trim() // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)
    name?.length ?: return // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)
    name.isEmpty() || return
}
// endregion
