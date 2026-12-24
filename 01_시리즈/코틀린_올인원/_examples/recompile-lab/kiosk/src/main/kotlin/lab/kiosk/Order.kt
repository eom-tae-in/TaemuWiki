package lab.kiosk

import lab.menu.priceOf

// region order
class Order(val name: String, val count: Int) {
    fun total() = priceOf(name) * count
}
// endregion
