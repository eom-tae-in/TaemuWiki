// 대수적 데이터 타입 (노트 20-03_대수적_데이터_타입)
package core.paradigms

// region product-and-sum
enum class Size { SMALL, LARGE }

data class Coffee(val size: Size, val iced: Boolean)

sealed interface Drink {
    data class Brewed(val coffee: Coffee) : Drink

    data class Bottled(val label: String) : Drink

    data object Water : Drink
}

fun allCoffees(): List<Coffee> = Size.entries.flatMap { size -> listOf(Coffee(size, false), Coffee(size, true)) }
// endregion

// region bad-state
data class LooseScreen(val loading: Boolean, val items: List<String>?, val error: String?)

fun showLoose(screen: LooseScreen): String = when {
    screen.loading -> "불러오는 중"
    screen.error != null -> "실패: ${screen.error}"
    screen.items != null -> screen.items.joinToString()
    else -> "?"
}
// endregion

// region good-state
sealed interface Screen {
    data object Loading : Screen

    data class Ready(val items: List<String>) : Screen

    data class Failed(val reason: String, val tries: Int) : Screen
}

fun show(screen: Screen): String = when (screen) {
    Screen.Loading -> "불러오는 중"
    is Screen.Ready if screen.items.isEmpty() -> "아직 비었어요"
    is Screen.Ready -> screen.items.joinToString()
    is Screen.Failed if screen.tries < 3 -> "다시 해 볼게요"
    is Screen.Failed -> "실패: ${screen.reason}"
}
// endregion

// region transition
sealed interface Delivery {
    data object Preparing : Delivery

    data class OnTheWay(val rider: String) : Delivery

    data class Arrived(val rider: String, val hour: Int) : Delivery

    data class Canceled(val reason: String) : Delivery
}

sealed interface DeliveryEvent {
    data class PickedUp(val rider: String) : DeliveryEvent

    data class HandedOver(val hour: Int) : DeliveryEvent

    data class CancelAsked(val reason: String) : DeliveryEvent
}

fun Delivery.on(event: DeliveryEvent): Delivery = when (this) {
    Delivery.Preparing -> when (event) {
        is DeliveryEvent.PickedUp -> Delivery.OnTheWay(event.rider)
        is DeliveryEvent.CancelAsked -> Delivery.Canceled(event.reason)
        is DeliveryEvent.HandedOver -> this
    }
    is Delivery.OnTheWay -> when (event) {
        is DeliveryEvent.HandedOver -> Delivery.Arrived(rider, event.hour)
        is DeliveryEvent.PickedUp, is DeliveryEvent.CancelAsked -> this
    }
    is Delivery.Arrived, is Delivery.Canceled -> this
}
// endregion

// region recursive
sealed interface Formula {
    data class Number(val value: Int) : Formula

    data class Sum(val left: Formula, val right: Formula) : Formula

    data class Product(val left: Formula, val right: Formula) : Formula
}

fun Formula.value(): Int = when (this) {
    is Formula.Number -> value
    is Formula.Sum -> left.value() + right.value()
    is Formula.Product -> left.value() * right.value()
}

fun Formula.text(): String = when (this) {
    is Formula.Number -> value.toString()
    is Formula.Sum -> "(${left.text()} + ${right.text()})"
    is Formula.Product -> "${left.text()} * ${right.text()}"
}
// endregion
