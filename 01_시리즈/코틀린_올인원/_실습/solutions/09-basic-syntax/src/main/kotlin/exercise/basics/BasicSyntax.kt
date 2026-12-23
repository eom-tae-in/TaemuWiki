package exercise.basics

fun splitBill(total: Int, people: Int): String {
    val share = total / people
    val left = total % people
    return if (left == 0) "1인당 ${share}원" else "1인당 ${share}원, 남은 ${left}원"
}

fun passwordProblem(password: String): String = when {
    ' ' in password -> "공백은 쓸 수 없어요"
    password.length < 8 -> "8자 이상이어야 해요"
    password.none { it in '0'..'9' } -> "숫자가 있어야 해요"
    else -> "좋아요"
}

fun clapGame(last: Int): List<String> {
    val said = mutableListOf<String>()
    for (number in 1..last) {
        said += when {
            number % 15 == 0 -> "짝쿵"
            number % 3 == 0 -> "짝"
            number % 5 == 0 -> "쿵"
            else -> number.toString()
        }
    }
    return said
}

fun averageScore(lines: List<String>): Double? {
    var sum = 0
    var count = 0
    for (line in lines) {
        if (line == "끝") break
        val score = line.toIntOrNull() ?: continue
        if (score !in 0..100) continue
        sum += score
        count++
    }
    return if (count == 0) null else sum.toDouble() / count
}

fun stepsToOne(start: Int): Int {
    var number = start.toLong()
    var steps = 0
    while (number != 1L) {
        number = if (number % 2 == 0L) number / 2 else number * 3 + 1
        steps++
    }
    return steps
}
