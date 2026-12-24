// 노트: 48-04. 공식 컴파일러 플러그인이 바꾸는 것과 바꾸지 않는 것.
package cafe

// region open
annotation class Extendable

@Extendable
class OrderService {
    fun accept(menu: String): String = "$menu 주문"
}

class Receipt(val total: Int)
// endregion

// region noarg
annotation class Loadable

@Loadable
class Guest(val name: String, val visits: Int) {
    val label = "$name 님"
}
// endregion
