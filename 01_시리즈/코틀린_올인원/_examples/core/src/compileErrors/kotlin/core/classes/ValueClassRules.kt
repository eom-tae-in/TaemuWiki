// 노트: 13-11_value_class
package core.classes.errors

// region value-class-rules
@JvmInline
value class UserId(val value: Int)

@JvmInline
value class OrderId(val value: Int)

@JvmInline
value class Point(val x: Int, val y: Int) // ❌ 컴파일 오류(INLINE_CLASS_CONSTRUCTOR_WRONG_PARAMETERS_SIZE)

fun cancel(user: UserId, order: OrderId) {}

fun valueClassRules(user: UserId, order: OrderId) {
    cancel(order, user) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    cancel(user, 3) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    user === user // ❌ 컴파일 오류(FORBIDDEN_IDENTITY_EQUALS)
}
// endregion
