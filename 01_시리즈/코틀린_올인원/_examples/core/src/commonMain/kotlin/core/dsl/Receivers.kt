// 노트: 21-05_암시적_수신_객체와_이름_해석(심화)
package core.dsl

// region cast
class Floor {
    fun name() = "층의 이름"
    fun lamp() = "층의 등"
    fun size(value: Any) = "층의 size"
    fun Desk.move() = "층이 책상을 옮겨요"
}

class Desk {
    fun size(value: String) = "책상의 size"
}

fun Desk.name() = "책상에 붙인 name"
fun lamp() = "최상위 lamp"
fun bell() = "최상위 bell"
// endregion

// region order
fun order(): List<String> = with(Floor()) {
    with(Desk()) {
        listOf(name(), lamp(), bell())
    }
}
// endregion

// region arguments
fun arguments(): List<String> = with(Floor()) {
    with(Desk()) {
        listOf(size("작은"), size(120))
    }
}
// endregion

// region two-receivers
fun twoReceivers(): String = with(Floor()) {
    with(Desk()) { move() }
}
// endregion

// region local
fun local(): List<String> = with(Floor()) {
    fun name() = "지역 name"
    listOf(name(), this.name())
}
// endregion

// region labels
class Office {
    private val floor = Floor()

    fun Desk.report(): List<Boolean> = with(floor) {
        listOf(this === floor, this@report is Desk, this@Office.floor === floor)
    }

    fun run(): List<Boolean> = Desk().report()
}
// endregion
