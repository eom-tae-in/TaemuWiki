// 노트: 21-01_DSL이란_무엇인가
package core.dsl

// region item
data class Item(val name: String, val count: Int, val store: String)
// endregion

// region plain
val plainList: List<Item> = listOf(
    Item("우유", 2, "마트"),
    Item("계란", 1, "마트"),
    Item("식빵", 1, "빵집"),
)
// endregion

// region use
val weekend: List<Item> = shopping {
    "우유" x 2
    +"계란"
    store("빵집") {
        "식빵" x 1
    }
}
// endregion

// region peeled
val peeled: List<Item> = shopping("마트", {
    "우유".x(2)
    "계란".unaryPlus()
    this.store("빵집", {
        "식빵".x(1)
    })
})
// endregion

// region definition
class Shopping(private val store: String) {
    private val items = mutableListOf<Item>()

    infix fun String.x(count: Int) { items += Item(this, count, store) }

    operator fun String.unaryPlus() { this x 1 }

    fun store(name: String, block: Shopping.() -> Unit) {
        items += shopping(name, block)
    }

    fun toList(): List<Item> = items.toList()
}

fun shopping(store: String = "마트", block: Shopping.() -> Unit): List<Item> {
    val list = Shopping(store)
    list.block()
    return list.toList()
}
// endregion

// region code-inside
fun party(guests: Int): List<Item> = shopping {
    "물" x guests
    if (guests > 5) +"케이크"
    for (day in 1..2) "간식 $day" x guests
}
// endregion

// region invoke
class Shop(private val name: String) {
    operator fun invoke(block: Shopping.() -> Unit): List<Item> = shopping(name, block)
}

val bakery = Shop("빵집")
val bread: List<Item> = bakery { "식빵" x 1 }
// endregion
