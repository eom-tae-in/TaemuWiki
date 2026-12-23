// 노트: 14-01_프로퍼티와_접근자
package core.delegation.errors

// region property-rules
class Box(val width: Int) {
    val area: Int = width * width
        get() = field
    val half: Int = 1 // ❌ 컴파일 오류(PROPERTY_INITIALIZER_NO_BACKING_FIELD)
        get() = width / 2
}

fun propertyRules(box: Box) {
    box.width = 3 // ❌ 컴파일 오류(VAL_REASSIGNMENT)
}
// endregion
