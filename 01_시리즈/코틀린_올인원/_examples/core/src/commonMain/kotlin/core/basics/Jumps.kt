// 노트: 09-08_return·break·continue와_레이블
package core.basics

// region break-continue
fun sumUntilStop(lines: List<String>): Int {
    var sum = 0
    for (line in lines) {
        if (line == "끝") break
        val number = line.toIntOrNull() ?: continue
        sum += number
    }
    return sum
}
// endregion

// region labels
fun firstPairWithSum(numbers: List<Int>, target: Int): Pair<Int, Int>? {
    var found: Pair<Int, Int>? = null
    outer@ for (first in numbers.indices) {
        for (second in first + 1..<numbers.size) {
            if (numbers[first] + numbers[second] == target) {
                found = Pair(first, second)
                break@outer
            }
        }
    }
    return found
}
// endregion

// region return-instead
fun firstPairWithReturn(numbers: List<Int>, target: Int): Pair<Int, Int>? {
    for (first in numbers.indices) {
        for (second in first + 1..<numbers.size) {
            if (numbers[first] + numbers[second] == target) return Pair(first, second)
        }
    }
    return null
}
// endregion

// region lambda-returns
fun skipThree(numbers: List<Int>): List<Int> {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 3) return@forEach
        seen += it
    }
    return seen
}

fun stopAtThree(numbers: List<Int>): List<Int> {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 3) return seen
        seen += it
    }
    return seen + 100
}
// endregion

// region inline-lambda
fun totalOfValid(lines: List<String>): Int {
    var total = 0
    for (line in lines) {
        val price = line.toIntOrNull() ?: run {
            if (line == "끝") break
            continue
        }
        total += price
    }
    return total
}
// endregion

// region do-while-continue
fun roundsWithContinue(): Int {
    var rounds = 0
    do {
        rounds++
        if (rounds < 3) continue
    } while (rounds < 3)
    return rounds
}
// endregion
