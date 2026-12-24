// 노트: 61-04_명령줄_도구_만들기
package tool

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.terminal
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.defaultStdin
import com.github.ajalt.clikt.parameters.types.inputStream
import com.github.ajalt.clikt.parameters.types.int

// region command
class SalesTotal : CliktCommand("sales-total") {
    override fun help(context: Context) = "메뉴마다 매출을 더해요"

    private val source by argument("파일", help = "없으면 표준 입력을 읽음")
        .inputStream().defaultStdin()
    private val atLeast by option(help = "이 금액보다 적은 메뉴는 빼요")
        .int().default(0)

    override fun run() {
        val report = report(source.bufferedReader().lineSequence())
        for ((menu, total) in report.totals) {
            if (total >= atLeast) terminal.rawPrint("$menu\t$total\n")
        }
        report.problems.forEach { echo(it, err = true) }
        if (report.problems.isNotEmpty()) throw ProgramResult(2)
    }
}

fun main(args: Array<String>) = SalesTotal().main(args)
// endregion
