// 체크포인트 정답: 거래와 한 줄 읽기 (안내 실습_00_콘솔_가계부, 해설 해설_00_콘솔_가계부)
package exercise.ledger

sealed interface Transaction {
    val date: String
    val amount: Int

    data class Income(override val date: String, override val amount: Int, val source: String) : Transaction

    data class Expense(override val date: String, override val amount: Int, val category: String) : Transaction

    data class Transfer(
        override val date: String,
        override val amount: Int,
        val from: String,
        val to: String,
    ) : Transaction
}

sealed interface Problem {
    data object BlankLine : Problem

    data class WrongCells(val count: Int) : Problem

    data class BadDate(val text: String) : Problem

    data class UnknownKind(val text: String) : Problem

    data class BadAmount(val text: String) : Problem

    data object NoDetail : Problem

    data class BadTransfer(val text: String) : Problem
}

sealed interface ParsedLine {
    data class Valid(val transaction: Transaction) : ParsedLine

    data class Invalid(val problem: Problem) : ParsedLine
}

fun parseLine(line: String): ParsedLine {
    if (line.isBlank()) return ParsedLine.Invalid(Problem.BlankLine)
    val cells = line.split("|").map { it.trim() }
    if (cells.size != 4) return ParsedLine.Invalid(Problem.WrongCells(cells.size))
    val (date, kind, amountText, detail) = cells
    if (!isDate(date)) return ParsedLine.Invalid(Problem.BadDate(date))
    if (kind !in setOf("수입", "지출", "이체")) return ParsedLine.Invalid(Problem.UnknownKind(kind))
    val amount = parseAmount(amountText) ?: return ParsedLine.Invalid(Problem.BadAmount(amountText))
    if (detail.isEmpty()) return ParsedLine.Invalid(Problem.NoDetail)
    return when (kind) {
        "수입" -> ParsedLine.Valid(Transaction.Income(date, amount, detail))
        "지출" -> ParsedLine.Valid(Transaction.Expense(date, amount, detail))
        else -> parseTransfer(date, amount, detail)
    }
}

private fun parseTransfer(date: String, amount: Int, detail: String): ParsedLine {
    val accounts = detail.split(">").map { it.trim() }
    if (accounts.size != 2 || accounts.any { it.isEmpty() }) return ParsedLine.Invalid(Problem.BadTransfer(detail))
    return ParsedLine.Valid(Transaction.Transfer(date, amount, accounts[0], accounts[1]))
}

fun parseAmount(text: String): Int? = text.replace(",", "").toIntOrNull()?.takeIf { it > 0 }

fun isDate(text: String): Boolean {
    val parts = text.split("-")
    if (parts.map { it.length } != listOf(4, 2, 2)) return false
    if (parts.any { part -> part.any { it !in '0'..'9' } }) return false
    return parts[1].toInt() in 1..12 && parts[2].toInt() in 1..31
}

fun explain(problem: Problem): String = when (problem) {
    Problem.BlankLine -> "빈 줄이에요"
    is Problem.WrongCells -> "칸이 4개여야 해요: ${problem.count}개"
    is Problem.BadDate -> "날짜가 이상해요: ${problem.text}"
    is Problem.UnknownKind -> "모르는 종류예요: ${problem.text}"
    is Problem.BadAmount -> "금액이 이상해요: ${problem.text}"
    Problem.NoDetail -> "내용이 비었어요"
    is Problem.BadTransfer -> "이체는 '어디 > 어디'로 적어요: ${problem.text}"
}
