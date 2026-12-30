// 노트: 62-03. 라이브러리 price 1.0. 10원 아래를 버리지 않는 버그가 있다.
package price

// region fat
/** 할인한 금액. 10원 아래는 버린다 */
inline fun discounted(percent: Int, price: () -> Int): Int =
    price() * (100 - percent) / 100
// endregion

// region thin
inline fun discountedThin(percent: Int, price: () -> Int): Int =
    cut(price(), percent)

@PublishedApi
internal fun cut(price: Int, percent: Int): Int =
    price * (100 - percent) / 100
// endregion
