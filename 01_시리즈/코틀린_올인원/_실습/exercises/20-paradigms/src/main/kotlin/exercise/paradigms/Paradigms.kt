// 실습: 객체지향과 함수형 (노트 20-99_객체지향과_함수형_복습, 안내 실습_20_객체지향과_함수형)
package exercise.paradigms

/**
 * 1. 물통. 0에서 capacity까지만 담는다.
 *
 * pour는 넘치는 만큼을 돌려주고, drink는 모자라면 있는 만큼만 마시고 마신 양을 돌려준다.
 * 음수를 받으면 IllegalArgumentException이고 물의 양은 그대로다. history는 물의 양이 바뀔 때마다
 * 바뀐 뒤의 양을 적은 목록이다. 돌려준 history는 나중에 바뀌지 않고, 바깥에서 고쳐도 물통에 영향이 없다.
 */
class Bottle(val capacity: Int) {
    val amount: Int get() = TODO("1번 문제")

    fun pour(ml: Int): Int = TODO("1번 문제")

    fun drink(ml: Int): Int = TODO("1번 문제")

    fun history(): List<Int> = TODO("1번 문제")
}

fun interface Greeter {
    fun greet(name: String): String
}

/** 2-1. 안쪽 인사말의 앞뒤에 mark를 붙인다 */
class Decorated(private val inner: Greeter, private val mark: String) : Greeter {
    override fun greet(name: String): String = TODO("2번 문제")
}

/** 2-2. 같은 이름은 안쪽을 한 번만 부르고, 그 결과를 기억해 다시 쓴다 */
class Remembering(private val inner: Greeter) : Greeter {
    override fun greet(name: String): String = TODO("2번 문제")
}

/** 3. 여러 변환을 앞에서부터 차례로 하는 변환 하나로 잇는다. 빈 목록이면 받은 글을 그대로 돌려준다 */
fun pipeline(steps: List<(String) -> String>): (String) -> String = TODO("3번 문제")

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

/**
 * 4. 음악 재생기.
 *
 * Play: 어느 상태든 그 곡을 0초부터 재생. Pause: 재생 중일 때만 멈춘다. Resume: 멈췄을 때만 이어서 재생.
 * Stop: 어느 상태든 꺼진다. Tick: 재생 중일 때만 그만큼 흐른다. 그 밖에는 상태가 그대로다.
 */
fun Player.press(button: Button): Player = TODO("4번 문제")

/** 5. 처음 상태부터 단추를 하나씩 누른 뒤의 상태까지 모두 담은 목록 */
fun playHistory(buttons: List<Button>): List<Player> = TODO("5번 문제")

data class Shop(val name: String, val owner: Owner, val menus: List<Menu>)

data class Owner(val name: String, val contact: Contact)

data class Contact(val phone: String, val email: String)

data class Menu(val name: String, val price: Int)

/** 6-1. 주인의 전화번호만 바꾼 새 가게. 받은 가게는 그대로다 */
fun changePhone(shop: Shop, phone: String): Shop = TODO("6번 문제")

/** 6-2. 이름이 menuName인 메뉴의 값만 바꾼 새 가게. 메뉴의 순서는 그대로다. 그런 메뉴가 없으면 받은 가게와 같다 */
fun changePrice(shop: Shop, menuName: String, price: Int): Shop = TODO("6번 문제")
