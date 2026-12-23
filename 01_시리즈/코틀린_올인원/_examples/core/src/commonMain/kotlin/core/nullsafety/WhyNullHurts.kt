// 노트: 11-01_null이_문제인_이유
package core.nullsafety

// region magic-number
fun ageOrMinusOne(name: String): Int = when (name) {
    "다온" -> 30
    "하람" -> 40
    else -> -1                               // 모르면 -1로 하기로 약속했다
}

fun averageWithMagic(names: List<String>): Double = names.map { ageOrMinusOne(it) }.average()
// endregion

// region nullable-age
fun ageOrNull(name: String): Int? = when (name) {
    "다온" -> 30
    "하람" -> 40
    else -> null                             // 모른다는 사실이 타입에 드러난다
}

fun averageOfKnown(names: List<String>): Double = names.mapNotNull { ageOrNull(it) }.average()
// endregion

// region shop
class Address(val city: String?)
class Customer(val name: String, val address: Address?)
class Order(val customer: Customer?, var memo: String? = null)
// endregion

// region forced
fun cityLengthForced(order: Order): Int = order.customer!!.address!!.city!!.length
// endregion

// region leaking-this
open class Screen {
    val lines = mutableListOf<String>()

    init {
        lines += describe()                  // 하위 클래스의 프로퍼티가 채워지기 전에 불린다
    }

    open fun describe(): String = "빈 화면"
}

class TitleScreen(private val title: String) : Screen() {
    override fun describe(): String = "제목: $title"
}
// endregion
