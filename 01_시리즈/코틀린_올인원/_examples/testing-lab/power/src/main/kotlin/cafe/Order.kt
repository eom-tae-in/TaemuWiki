// 노트: 49-04. 실패했을 때 속을 보고 싶은 데이터.
package cafe

// region order
data class Order(val guest: String, val prices: List<Int>) {
    val total: Int get() = prices.sum()
}
// endregion
