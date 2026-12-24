package handbook

// region discount
/**
 * 할인한 가격을 원 단위로 버려서 돌려줘요.
 *
 * [rate]는 퍼센트예요. 여럿이 나눠 낼 때는 [splitBill]을 써요.
 *
 * @throws IllegalArgumentException [rate]가 0부터 100 사이가 아닐 때
 * @sample handbook.samples.discountSample
 */
public fun discount(price: Int, rate: Int): Int {
    require(rate in 0..100) { "할인율은 0부터 100까지예요: $rate" }
    return price * (100 - rate) / 100
}
// endregion

/** [total]을 [people]명이 나눠 낼 때 한 사람이 낼 금액이에요. 모자라지 않게 올려요. */
public fun splitBill(total: Int, people: Int): Int = (total + people - 1) / people
