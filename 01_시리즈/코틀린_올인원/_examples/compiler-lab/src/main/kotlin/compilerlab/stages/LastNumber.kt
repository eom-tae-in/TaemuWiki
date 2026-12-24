// 노트: 47-06. 숫자 세기로 바뀐 for가 가장 큰 Int에서도 멈추는지 본다.
package compilerlab.stages

// region last-number
fun lastTwoNumbers(): List<Int> = buildList {
    for (number in Int.MAX_VALUE - 1..Int.MAX_VALUE) add(number)
}
// endregion
