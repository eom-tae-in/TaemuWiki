package lab.kiosk

import lab.menu.withLog

fun main() {
    println(sign())
    withLog { println(receipt(Order("라테", 2))) }
    println("행사 가격 ${eventPrice()}원")
}
