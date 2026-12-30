// 노트: 14-03_명시적_backing_field
package core.delegation.errors

// region backing-field-rules
class Cart {
    val items: List<String>
        field = mutableListOf<String>()
}

class Wrong {
    var changing: List<String> // ❌ 컴파일 오류(VAR_PROPERTY_WITH_EXPLICIT_BACKING_FIELD)
        field = mutableListOf<String>()
}

fun outside(cart: Cart) {
    cart.items.add("사과") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
