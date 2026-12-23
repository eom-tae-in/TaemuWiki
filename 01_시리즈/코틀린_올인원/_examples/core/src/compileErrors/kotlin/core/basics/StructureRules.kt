// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-01_프로그램의_기본_구조 §9
package core.basics.errors

// region structure-rules
val openingMessage = "$shopName 문을 열어요" // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)
val shopName = "코틀린 카페"

fun opening(): String = "${closingTime}에 문을 닫아요" // 함수 안에서는 아래의 선언도 쓸 수 있다
val closingTime = "오후 9시"
// endregion

// region default-imports
val rounded = 2.5.roundToInt() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
