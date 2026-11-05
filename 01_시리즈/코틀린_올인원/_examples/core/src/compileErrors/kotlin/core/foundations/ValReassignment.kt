// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 02-01_변수와_메모리 §9, 09-02_val과_var
package core.foundations.errors

class Counter(var count: Int)

// region val-reassignment
fun reassignVal(): Int {
    val counter = Counter(1)
    counter.count = 2            // 된다: 객체의 내용을 바꾸는 것
    counter = Counter(3) // ❌ 컴파일 오류(VAL_REASSIGNMENT)
    return counter.count
}
// endregion
