// 노트: 13-04_상속과_오버라이드
package core.classes

// region open-override
open class Animal(val name: String) {
    open fun sound(): String = "..."
    fun introduce(): String = "$name: ${sound()}"            // 어떤 sound가 불릴지는 객체가 정한다
}

class Dog(name: String) : Animal(name) {
    override fun sound(): String = "멍멍"
}

class Puppy(name: String) : Animal(name) {
    override fun sound(): String = super.sound() + "낑"       // 부모의 것을 이어 쓴다
}
// endregion

// region dispatch
fun chorus(): List<String> {
    val animals: List<Animal> = listOf(Dog("바둑이"), Puppy("콩이"), Animal("누구"))
    return animals.map { it.introduce() }
}
// endregion

// region abstract
abstract class Report {
    abstract val title: String
    protected abstract fun lines(): List<String>

    fun render(): String = (listOf("# $title") + lines()).joinToString("\n")
}

class SalesReport(private val sales: Map<String, Int>) : Report() {
    override val title: String = "판매"
    override fun lines(): List<String> = sales.map { (menu, count) -> "- $menu $count" }
}
// endregion

// region conflict
interface Swimmer {
    fun move(): String = "헤엄친다"
}

interface Walker {
    fun move(): String = "걷는다"
}

class Duck : Swimmer, Walker {
    override fun move(): String = "${super<Walker>.move()}, ${super<Swimmer>.move()}"
}
// endregion

// region fragile
open class Basket {
    private val items = mutableListOf<String>()
    val size: Int get() = items.size
    open fun add(item: String) { items += item }
    open fun addAll(newItems: List<String>) { for (item in newItems) add(item) }
}

class CountingBasket : Basket() {
    var added: Int = 0
        private set

    override fun add(item: String) { added += 1; super.add(item) }
    override fun addAll(newItems: List<String>) { added += newItems.size; super.addAll(newItems) }
}
// endregion

// region composition
class CountedBasket(private val basket: Basket = Basket()) {
    var added: Int = 0
        private set

    fun addAll(newItems: List<String>) {
        added += newItems.size
        basket.addAll(newItems)
    }
}
// endregion
