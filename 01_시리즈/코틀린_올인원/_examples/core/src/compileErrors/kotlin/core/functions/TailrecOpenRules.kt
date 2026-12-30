// 노트: 12-03_지역_함수·infix·tailrec
package core.functions.errors

// region tailrec-open-rules
open class Counter {
    tailrec open fun down(n: Int): Int = if (n == 0) 0 else down(n - 1) // ❌ 컴파일 오류(TAILREC_ON_VIRTUAL_MEMBER_ERROR)
}
// endregion
