package exercise.dsl

data class Question(val text: String, val choices: List<String>)

data class Survey(val title: String, val questions: List<Question>)

@DslMarker
annotation class SurveyDsl

@SurveyDsl
class QuestionBuilder(private val text: String) {
    private val choices = mutableListOf<String>()

    fun choice(text: String) {
        require(text !in choices) { "\"${this.text}\"에 같은 답이 두 번 있어요: $text" }
        choices += text
    }

    operator fun String.unaryPlus() = choice(this)

    fun build(): Question {
        require(choices.size >= 2) { "\"$text\"에는 고를 것이 둘 이상 있어야 해요. 지금은 $choices" }
        return Question(text, choices.toList())
    }
}

@SurveyDsl
class SurveyBuilder(private val title: String) {
    private val questions = mutableListOf<Question>()

    fun question(text: String, block: QuestionBuilder.() -> Unit) {
        questions += QuestionBuilder(text).apply(block).build()
    }

    infix fun String.scale(range: IntRange) = question(this) {
        for (number in range) choice(number.toString())
    }

    fun build(): Survey = Survey(title, questions.toList())
}

fun survey(title: String, block: SurveyBuilder.() -> Unit): Survey = SurveyBuilder(title).apply(block).build()
