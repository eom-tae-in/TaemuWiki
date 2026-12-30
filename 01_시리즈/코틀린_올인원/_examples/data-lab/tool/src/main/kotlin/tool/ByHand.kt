// 노트: 61-04_명령줄_도구_만들기. 라이브러리 없이 만든 가장 작은 도구
package tool

import kotlin.system.exitProcess

// region by-hand
fun main() {
    val report = report(generateSequence(::readlnOrNull))
    report.totals.forEach { (menu, total) -> println("$menu\t$total") }
    report.problems.forEach(System.err::println)
    if (report.problems.isNotEmpty()) exitProcess(2)
}
// endregion
