package cafe

// region order
class Order(val sizes: List<Int?>, val total: UInt) {
    fun printTickets(copies: Int = 2) = println("영수증 $copies 장")
}
// endregion
