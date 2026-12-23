// 노트: 09-01_프로그램의_기본_구조 §5, §9
package core.basics

// region line-breaks
fun operatorAtTheEnd(): Int {
    val total = 1_000 +
        500
    return total
}

@Suppress("UNUSED_EXPRESSION")
fun operatorAtTheStart(): Int {
    val total = 1_000
        +500
    return total
}
// endregion

// region default-argument-doc
/**
 * [price]에 [rate]만큼 할인을 적용한 값을 돌려줘요.
 *
 * @param price 원 단위 가격
 * @param rate 할인율(%). 0부터 100까지
 * @return 할인된 가격. 1원 미만은 버려요
 */
fun discounted(price: Int, rate: Int): Int = price * (100 - rate) / 100
// endregion
