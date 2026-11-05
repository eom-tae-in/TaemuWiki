// 03-01 식과 문 — 값을 만드는 것과 일을 하는 것, 평가 순서, 부수 효과
package core.foundations.programming

// region expressions
/** 식(expression)은 값을 만든다. 코틀린에서는 if와 when도 식이라서 결과를 바로 변수에 담을 수 있다. */
fun describeScore(score: Int): String {
    val passed = score >= 60                 // 비교식: Boolean 값을 만든다
    val label = if (passed) "합격" else "불합격"   // if 식: 두 갈래 중 하나의 값을 만든다
    val grade = when {                       // when 식: 여러 갈래 중 하나의 값을 만든다
        score >= 90 -> "A"
        score >= 80 -> "B"
        score >= 60 -> "C"
        else -> "F"
    }
    return "$label($grade)"                  // 문자열 템플릿도 식이다
}
// endregion

// region statements
/** 문(statement)은 일을 한다. 대입과 반복은 값을 만들지 않고 상태를 바꾼다. */
fun sumUpTo(n: Int): Int {
    var total = 0                            // 선언: total이라는 이름을 만든다
    for (i in 1..n) {                        // 반복문: 몸체를 여러 번 실행한다
        total += i                           // 대입: total이 담은 값을 바꾼다 (값을 만들지 않는다)
    }
    return total
}
// endregion

// region evaluation-order
/** 이름을 기록하고 값을 돌려준다. 언제 평가되는지 보려고 쓴다. */
fun traced(log: MutableList<String>, name: String, value: Int): Int {
    log += name
    return value
}

fun area(width: Int, height: Int): Int = width * height

fun evaluationOrder(): List<String> {
    val log = mutableListOf<String>()
    area(traced(log, "가로", 3), traced(log, "세로", 4))                  // 인자는 왼쪽부터
    area(height = traced(log, "세로(이름)", 4), width = traced(log, "가로(이름)", 3))   // 이름 있는 인자도 쓴 순서대로
    return log
}
// endregion

// region side-effects
var counter = 0

/** 부를 때마다 바깥 상태(counter)를 바꾸는 함수: 부수 효과가 있다. */
fun next(): Int {
    counter += 1
    return counter
}

fun sideEffectsAndOrder(): Int {
    counter = 0
    return next() + next() * 10              // 왼쪽 next()가 먼저: 1 + 2 * 10 = 21
}
// endregion

// region short-circuit
fun shortCircuit(): List<String> {
    val log = mutableListOf<String>()
    val a = traced(log, "왼쪽", 0) > 0 && traced(log, "오른쪽", 1) > 0   // 왼쪽이 거짓이면 오른쪽은 평가하지 않는다
    val b = traced(log, "왼쪽2", 1) > 0 || traced(log, "오른쪽2", 1) > 0 // 왼쪽이 참이면 오른쪽은 평가하지 않는다
    log += "a=$a, b=$b"
    return log
}
// endregion

// region unit
/** 일만 하고 쓸 만한 값을 돌려주지 않는 함수의 반환 타입은 Unit이다. 호출도 식이지만 그 값은 Unit 하나뿐이다. */
fun greet(log: MutableList<String>, name: String) {
    log += "안녕, $name"
}

fun unitValue(): Any {
    val log = mutableListOf<String>()
    val result = greet(log, "코틀린")         // 호출은 식이라 결과를 담을 수는 있다
    return result                            // Unit
}
// endregion
