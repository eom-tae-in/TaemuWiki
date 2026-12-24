package cafe

// region shop
class MenuPrinter {
    fun printAll(names: List<String>) = names.forEach { println(it) }
    fun printLoud(name: String) = println(name.uppercase())
}

class Discount

fun main(args: Array<String>) {
    MenuPrinter().printAll(listOf("라테", "모카"))
    println(Class.forName("cafe.${args[0]}"))   // 이름으로 찾는다
}
// endregion
