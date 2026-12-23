// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-04_문자열_기초 §9
package core.basics.errors

// region string-rules
fun stringRules(price: Int) {
    println("$price원") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    println("${price}원")
    val word = "라테"
    word[0] = '카' // ❌ 컴파일 오류(NO_SET_METHOD)
}
// endregion
