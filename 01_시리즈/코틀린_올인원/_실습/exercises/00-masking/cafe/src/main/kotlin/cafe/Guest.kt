package cafe

import masking.Secret

data class Guest(val name: String, @Secret val phone: String, @Secret val birthYear: Int)

/** 가릴 것이 없어서 아무것도 생기지 않아야 한다. */
data class Coffee(val name: String, val price: Int)

/** toString을 직접 적었으니 건드리지 않아야 한다. */
data class Card(@Secret val number: String) {
    override fun toString(): String = "카드 끝자리 ${number.takeLast(4)}"
}

open class Person(@Secret open val phone: String)

/** 부모에게서 물려받은 비밀도 가려야 한다. */
class Staff(@Secret val pay: Int, phone: String) : Person(phone)

/** 비밀을 덮어쓰면서 표시를 빠뜨렸다. 그래도 비밀이다. */
data class Courier(val name: String, override val phone: String) : Person(phone)

interface Reachable { val phone: String }
interface Contact { @Secret val phone: String }
typealias Private = Contact

/** 부모 둘 가운데 뒤의 것에만 표시가 있다. */
class Supplier(@Secret val price: Int, override val phone: String) : Reachable, Contact
data class Partner(override val phone: String) : Reachable, Contact

/** 표시가 있는 부모를 별명으로 이었다. */
class Driver(@Secret val pay: Int, override val phone: String) : Reachable, Private
