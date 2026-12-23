// 노트: 13-01_클래스와_생성자
package core.classes

// region smallest
class Cup(val menu: String, var amount: Int) {
    fun drink(ml: Int) {
        amount = maxOf(0, amount - ml)
    }
}

fun twoCups(): List<Int> {
    val latte = Cup("라테", 300)
    val mocha = Cup("모카", 200)
    latte.drink(120)
    return listOf(latte.amount, mocha.amount)       // 각자 자기 상태를 가진다
}
// endregion

// region parameter-or-property
class Greeting(name: String, val mark: String = "!") {
    val text: String = "안녕, ${name.trim()}$mark"   // name은 만들 때만 쓰고 사라진다
}
// endregion

// region init
class Ticket(val seat: String, val price: Int) {
    val row: Char

    init {
        require(price >= 0) { "값은 0 이상이어야 해요: $price" }
        require(seat.length >= 2) { "자리 모양이 아니에요: $seat" }
        row = seat.first()
    }
}
// endregion

// region secondary
class Temperature(val celsius: Double) {
    constructor(text: String) : this(text.removeSuffix("도").toDouble())
}
// endregion

// region named-creation
class Period private constructor(val days: Int) {
    companion object {
        fun ofDays(days: Int): Period = Period(days)
        fun ofWeeks(weeks: Int): Period = Period(weeks * 7)
    }
}
// endregion

// region encapsulation
class Account(initial: Int) {
    var balance: Int = initial
        private set                                  // 읽기는 누구나, 쓰기는 이 클래스만

    fun withdraw(amount: Int): Boolean {
        if (amount <= 0 || amount > balance) return false
        balance -= amount
        return true
    }
}
// endregion
