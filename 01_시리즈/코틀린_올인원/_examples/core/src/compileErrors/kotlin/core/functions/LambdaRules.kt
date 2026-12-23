// 노트: 12-05_람다_표현식
package core.functions.errors

// region lambda-rules
fun lambdaRules(): Int {
    val triple = { it * 3 } // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    val half: (Int) -> Int = { n -> return n / 2 } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
    val add: (Int, Int) -> Int = { n -> n + 1 } // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    return half(4)
}
// endregion
