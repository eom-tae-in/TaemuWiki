// 노트: 47-02. K1에서는 통과했고 2.0.0부터 오류인 코드.
package core.k2

// region open-val
open class Sign {
    open val text: String // ❌ 컴파일 오류(MUST_BE_INITIALIZED_OR_FINAL_OR_ABSTRACT)

    init { text = "영업 중" }
}
// endregion
