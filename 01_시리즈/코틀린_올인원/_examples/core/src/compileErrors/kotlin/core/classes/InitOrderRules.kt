// 노트: 13-02_객체_초기화_순서
package core.classes.errors

// region init-order-rules
class Label {
    val text = "[$word]" // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)
    val word = "코틀린"
}
// endregion
