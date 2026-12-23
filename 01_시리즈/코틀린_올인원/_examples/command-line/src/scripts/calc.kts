// region calc
val prices = args.map { it.toInt() }
val total = prices.sum()

println("${prices.size}개, 합계 ${total}원")
if (total >= 30_000) println("무료 배송")
// endregion
