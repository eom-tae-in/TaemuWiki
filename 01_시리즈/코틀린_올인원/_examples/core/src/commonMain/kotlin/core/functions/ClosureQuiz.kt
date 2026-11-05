// 노트 12-06_클로저 §11 확인 문제의 코드. 결과는 ClosuresTest가 검증한다.
package core.functions

// region quiz-1
fun quizLaterChange(): Int {
    var x = 1
    val f = { x * 10 }
    x = 2
    return f()        // 몇일까?
}
// endregion

// region quiz-4
fun sumOfPositivesWithoutCapture(numbers: List<Int>): Int =
    numbers.filter { it > 0 }.sum()     // 바깥 var 없이 같은 결과
// endregion
