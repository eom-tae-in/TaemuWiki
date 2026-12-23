// 실습 정답: 객체지향과 함수형 (안내 실습_20_객체지향과_함수형, 해설 해설_20_객체지향과_함수형)
package exercise.paradigms

class Bottle(val capacity: Int) {
    private val changes = mutableListOf<Int>()

    var amount: Int = 0
        private set(value) {
            if (field != value) changes += value
            field = value
        }

    fun pour(ml: Int): Int {
        require(ml >= 0) { "음수는 부을 수 없어요: $ml" }
        val poured = minOf(ml, capacity - amount)
        amount += poured
        return ml - poured
    }

    fun drink(ml: Int): Int {
        require(ml >= 0) { "음수는 마실 수 없어요: $ml" }
        val drunk = minOf(ml, amount)
        amount -= drunk
        return drunk
    }

    fun history(): List<Int> = changes.toList()
}

fun interface Greeter {
    fun greet(name: String): String
}

class Decorated(private val inner: Greeter, private val mark: String) : Greeter {
    override fun greet(name: String): String = "$mark${inner.greet(name)}$mark"
}

class Remembering(private val inner: Greeter) : Greeter {
    private val known = mutableMapOf<String, String>()

    override fun greet(name: String): String = known.getOrPut(name) { inner.greet(name) }
}

fun pipeline(steps: List<(String) -> String>): (String) -> String =
    { text -> steps.fold(text) { current, step -> step(current) } }

sealed interface Player {
    data object Stopped : Player

    data class Playing(val song: String, val second: Int) : Player

    data class Paused(val song: String, val second: Int) : Player
}

sealed interface Button {
    data class Play(val song: String) : Button

    data object Pause : Button

    data object Resume : Button

    data object Stop : Button

    data class Tick(val seconds: Int) : Button
}

fun Player.press(button: Button): Player = when (button) {
    is Button.Play -> Player.Playing(button.song, 0)
    Button.Stop -> Player.Stopped
    Button.Pause -> if (this is Player.Playing) Player.Paused(song, second) else this
    Button.Resume -> if (this is Player.Paused) Player.Playing(song, second) else this
    is Button.Tick -> if (this is Player.Playing) copy(second = second + button.seconds) else this
}

fun playHistory(buttons: List<Button>): List<Player> =
    buttons.runningFold<Button, Player>(Player.Stopped) { player, button -> player.press(button) }

data class Shop(val name: String, val owner: Owner, val menus: List<Menu>)

data class Owner(val name: String, val contact: Contact)

data class Contact(val phone: String, val email: String)

data class Menu(val name: String, val price: Int)

fun changePhone(shop: Shop, phone: String): Shop = shop.copy(
    owner = shop.owner.copy(contact = shop.owner.contact.copy(phone = phone)),
)

fun changePrice(shop: Shop, menuName: String, price: Int): Shop = shop.copy(
    menus = shop.menus.map { if (it.name == menuName) it.copy(price = price) else it },
)
