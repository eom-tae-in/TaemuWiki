// 07-06 코틀린 플랫폼 개요 — 플랫폼과 무관하게 같은 것과, 플랫폼마다 다른 것
package core.intro

// region language
/** 언어가 약속한 것: when은 위에서부터 처음 맞는 갈래 하나만 실행한다. */
fun ticketPrice(age: Int): Int = when {
    age < 8 -> 0
    age < 19 -> 7_000
    else -> 12_000
}
// endregion

// region platform
/** 플랫폼마다 다른 것: Double을 글자로 바꾼 모양. */
fun scoreText(score: Double): String = "점수: $score"

/** 플랫폼마다 다른 것: 0으로 나눈 결과. */
fun share(total: Int, people: Int): Int = total / people
// endregion

// region overflow
/** 네 플랫폼의 결과가 같지만, 언어 명세는 넘쳤을 때의 결과를 정하지 않은 것. */
fun nextOf(number: Int): Int = number + 1
// endregion
