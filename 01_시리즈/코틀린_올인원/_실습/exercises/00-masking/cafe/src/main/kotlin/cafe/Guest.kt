package cafe

import masking.Secret

data class Guest(val name: String, @Secret val phone: String, @Secret val birthYear: Int)

/** 가릴 것이 없어서 아무것도 생기지 않아야 한다. */
data class Coffee(val name: String, val price: Int)

/** toString을 직접 적었으니 건드리지 않아야 한다. */
data class Card(@Secret val number: String) {
    override fun toString(): String = "카드 끝자리 ${number.takeLast(4)}"
}
