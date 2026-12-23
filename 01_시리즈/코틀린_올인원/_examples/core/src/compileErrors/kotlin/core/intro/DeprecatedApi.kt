// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 07-04_코틀린이_진화하는_방식 §5. 앞부분의 선언은 core/intro/Deprecations.kt와 같다.
package core.intro.errors

fun priceWithTax(price: Int): Int = price + price / 10

@Deprecated("이름이 분명한 priceWithTax를 쓰세요", ReplaceWith("priceWithTax(price)"))
fun taxed(price: Int): Int = priceWithTax(price)

@Deprecated("이름이 분명한 priceWithTax를 쓰세요", ReplaceWith("priceWithTax(price)"), DeprecationLevel.ERROR)
fun addTax(price: Int): Int = priceWithTax(price)

@Deprecated("priceWithTax로 바뀌었어요", level = DeprecationLevel.HIDDEN)
fun calcTax(price: Int): Int = priceWithTax(price)

// region deprecated-calls
val first = taxed(1_000)     // 경고만 나오고 컴파일된다
val second = addTax(1_000) // ❌ 컴파일 오류(DEPRECATION_ERROR)
val third = calcTax(1_000) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
