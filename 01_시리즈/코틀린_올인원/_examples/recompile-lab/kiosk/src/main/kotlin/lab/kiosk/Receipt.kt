package lab.kiosk

// region receipt
fun receipt(order: Order): String = "${order.name} 합계 ${order.total()}원"
// endregion
