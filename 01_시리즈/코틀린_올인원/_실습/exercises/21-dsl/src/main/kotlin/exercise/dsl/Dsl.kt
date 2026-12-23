// 실습: DSL과 타입 안전 빌더 (노트 21-99_DSL과_타입_안전_빌더_복습, 안내 실습_21_DSL과_타입_안전_빌더)
package exercise.dsl

data class Question(val text: String, val choices: List<String>)

data class Survey(val title: String, val questions: List<Question>)

/** 5. DSL 표시로 만들고, 두 빌더에 붙인다 */
annotation class SurveyDsl

class QuestionBuilder(private val text: String) {
    /** 1. 고를 것을 하나 더한다. 4. 같은 것을 또 더하면 그 자리에서 IllegalArgumentException */
    fun choice(text: String): Unit = TODO("1번 문제")

    /** 2. +"김밥"은 choice("김밥")과 같다 */
    operator fun String.unaryPlus(): Unit = TODO("2번 문제")

    /** 1. 물음 하나를 완성한다. 4. 고를 것이 둘보다 적으면 IllegalArgumentException */
    fun build(): Question = TODO("1번 문제")
}

class SurveyBuilder(private val title: String) {
    /** 1. 물음을 하나 더한다 */
    fun question(text: String, block: QuestionBuilder.() -> Unit): Unit = TODO("1번 문제")

    /** 3. "매운 정도" scale 1..5는 고를 것이 "1", "2", "3", "4", "5"인 물음을 더한다 */
    infix fun String.scale(range: IntRange): Unit = TODO("3번 문제")

    /** 1. 설문지를 완성한다. 6. 돌려준 뒤에는 빌더를 더 만져도 바뀌지 않는다 */
    fun build(): Survey = TODO("1번 문제")
}

/** 1. 빈 빌더를 만들고, 블록으로 채우고, 완성본을 돌려준다 */
fun survey(title: String, block: SurveyBuilder.() -> Unit): Survey = TODO("1번 문제")
