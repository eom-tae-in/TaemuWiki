// 03-03 함수와 스코프 — 매개변수와 인자, 이름이 보이는 범위, 재귀와 호출 스택
package core.foundations.programming

// region parameters
/** weightKg, heightM은 매개변수: 함수가 받을 값에 붙인 이름이다. */
fun bmi(weightKg: Double, heightM: Double): Double = weightKg / (heightM * heightM)

fun bmiOfSample(): Double = bmi(72.0, 1.5)   // 72.0과 1.5는 인자: 호출할 때 실제로 넘기는 값이다
// endregion

// region scope
val greeting = "안녕"                           // 최상위 선언: 이 파일 어디서나 보인다

fun scopeDemo(): List<String> {
    val log = mutableListOf<String>()
    val name = "코틀린"                          // 함수 스코프: scopeDemo 안에서만 보인다
    if (name.isNotEmpty()) {
        val message = "$greeting, $name"         // 블록 스코프: 이 if 블록 안에서만 보인다
        log += message
    }
    for (i in 1..2) {
        val square = i * i                       // 반복마다 새로 생기는 i와 square
        log += "${i}의 제곱=$square"
    }
    return log                                   // 여기서는 message도 square도 보이지 않는다
}
// endregion

// region shadowing
fun shadowingDemo(): List<String> {
    val label = "바깥"
    val log = mutableListOf(label)
    run {
        val label = "안쪽"                       // 같은 이름의 새 변수: 바깥 label을 가린다
        log += label
    }
    log += label                                 // 블록을 나오면 다시 바깥 label
    return log
}
// endregion

// region recursion
/** n! = n × (n-1)!, 0! = 1. 자기 자신을 더 작은 문제로 부른다. */
fun factorial(n: Int): Long = if (n == 0) 1 else n * factorial(n - 1)

/** 재귀 호출이 쌓이고 풀리는 순서를 기록한다. */
fun countdownTrace(n: Int, log: MutableList<String> = mutableListOf()): List<String> {
    log += "→ countdown($n)"                     // 호출이 시작될 때
    if (n > 0) countdownTrace(n - 1, log)        // 더 작은 문제로 자기 자신을 부른다
    log += "← countdown($n)"                     // 그 호출이 끝나고 돌아올 때
    return log
}
// endregion

// region iteration
/** 같은 계산을 반복문으로: 호출 스택이 깊어지지 않는다. */
fun factorialLoop(n: Int): Long {
    var result = 1L
    for (i in 1..n) result *= i
    return result
}
// endregion

/** 끝나기 전까지 n개의 프레임이 쌓이는 재귀. 아주 큰 n에서는 스택이 넘친다(플랫폼마다 한계가 다르다). */
fun depthOf(n: Int): Int = if (n == 0) 0 else 1 + depthOf(n - 1)
