// 노트: 47-02. 이름이 같은 자바 필드와 코틀린 프로퍼티.
package interop.k2

// region same-name
class NewLabel : OldLabel() {
    val text get() = "코틀린 프로퍼티"
}
// endregion
