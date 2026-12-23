// 노트: 14-03_명시적_backing_field
package core.delegation

// region before
class OldCart {
    private val _items = mutableListOf<String>()            // 안에서 쓰는 이름
    val items: List<String> get() = _items                  // 밖에 보이는 이름

    fun add(item: String) {
        _items += item
    }
}
// endregion

// region after
class Cart {
    val items: List<String>
        field = mutableListOf<String>()                     // 밖에는 List, 안에서는 MutableList

    fun add(item: String) {
        items.add(item)
    }
}
// endregion

// region same-object
fun sameObject(): List<List<String>> {
    val cart = Cart()
    cart.add("사과")
    val seen = cart.items
    val copied = cart.items.toList()
    cart.add("배")
    return listOf(seen, copied)
}
// endregion

// region observable
interface Reading {
    val current: Int
}

class MutableReading(override var current: Int) : Reading

class Sensor {
    val reading: Reading
        field = MutableReading(0)

    fun measure(value: Int) {
        reading.current = value                             // 클래스 안에서는 MutableReading으로 보인다
    }
}
// endregion
