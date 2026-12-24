// 노트: 23-03_다중_필드_value_class
// 컴파일 옵션: -Xfull-value-classes
package preview.values.errors

// region shape
value class Counter(var count: Int, val name: String) // ❌ 컴파일 오류(VALUE_CLASS_CONSTRUCTOR_NOT_FINAL_READ_ONLY_PARAMETER)

value class Size(val width: Int, val height: Int) {
    val area = width * height // ❌ 컴파일 오류(PROPERTY_WITH_BACKING_FIELD_INSIDE_VALUE_CLASS)
}
// endregion

// region identity
value class Money(val amount: Long, val currency: String)

fun use(a: Money, b: Money) {
    println(a === b) // ❌ 컴파일 오류(FORBIDDEN_IDENTITY_EQUALS)
    val [amount, currency] = a // ❌ 컴파일 오류(COMPONENT_FUNCTION_MISSING)
    val more = a.copy(amount = 1) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
