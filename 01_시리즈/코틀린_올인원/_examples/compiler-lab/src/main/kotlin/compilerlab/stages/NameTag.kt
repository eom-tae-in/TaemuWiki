// 노트: 47-01, 47-06. 단계마다 어떻게 바뀌는지 따라가 볼 코드.
package compilerlab.stages

// region name-of
class Guest(val name: String)

fun nameOf(guest: Guest?) = guest?.name ?: "손님"
// endregion

// region count-to
fun countTo(last: Int) {
    for (number in 1..last) println(number)
}
// endregion
