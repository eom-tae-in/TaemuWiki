// 07-04 코틀린이 진화하는 방식 — 사용 중단의 세 단계(경고 → 오류 → 숨김)
package core.intro

// region deprecation-stages
fun priceWithTax(price: Int): Int = price + price / 10

@Deprecated("이름이 분명한 priceWithTax를 쓰세요", ReplaceWith("priceWithTax(price)"))
fun taxed(price: Int): Int = priceWithTax(price)                    // 1단계: 쓰면 경고

@Deprecated("이름이 분명한 priceWithTax를 쓰세요", ReplaceWith("priceWithTax(price)"), DeprecationLevel.ERROR)
fun addTax(price: Int): Int = priceWithTax(price)                   // 2단계: 쓰면 컴파일 오류

@Deprecated("priceWithTax로 바뀌었어요", level = DeprecationLevel.HIDDEN)
fun calcTax(price: Int): Int = priceWithTax(price)                  // 3단계: 소스에서는 없는 이름
// endregion
