package exercise.migration

/** 주문 한 줄 */
data class OrderLine @JvmOverloads constructor(
    val menu: String,
    val price: Int,
    val count: Int = 1,
    val memo: String? = null,
) {
    init {
        require(count >= 1) { "한 개부터 담아요: $count" }
    }

    val total: Int get() = price * count

    fun withCount(count: Int): OrderLine = copy(count = count)
}
