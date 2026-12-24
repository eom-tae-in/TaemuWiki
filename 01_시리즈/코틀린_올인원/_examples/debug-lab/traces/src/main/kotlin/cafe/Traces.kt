// 노트: 50-02. 같은 실수를 네 자리에서 터뜨려 스택의 모양을 본다.
package cafe

import kotlinx.coroutines.runBlocking

// region parse
fun parsePrice(text: String): Int {
    val number = text.trim().toIntOrNull()
    return requireNotNull(number) { "가격이 숫자가 아니에요: '$text'" }
}
// endregion

// region callers
class Menu(private val rows: List<String>) {
    fun viaLambda(): List<Int> = rows.map { parsePrice(it) }

    fun viaStored(): List<Int> {
        val parse = { row: String -> parsePrice(row) }
        return rows.map(parse)
    }

    fun viaSequence(): List<Int> = rows.asSequence().map { parsePrice(it) }.toList()

    companion object {
        fun load(): Menu = Menu(listOf("4500", "오천"))
    }
}
// endregion

suspend fun viaSuspend(): Int = parsePrice("오천")

fun trace(title: String, block: () -> Unit) {
    println("== $title")
    val error = runCatching(block).exceptionOrNull()!!
    println(error.stackTraceToString())
}

fun main() {
    val menu = Menu.load()
    trace("인라인 람다") { menu.viaLambda() }
    trace("변수에 담은 람다") { menu.viaStored() }
    trace("시퀀스") { menu.viaSequence() }
    trace("중단 함수") { runBlocking { viaSuspend() } }
}
