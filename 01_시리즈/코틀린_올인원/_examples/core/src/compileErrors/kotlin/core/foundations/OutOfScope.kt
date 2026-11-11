// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 03-03_함수와_스코프 §9
package core.foundations.errors

// region out-of-scope
fun outOfScope(score: Int): String {
    if (score >= 60) {
        val result = "합격"
    }
    return result // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
