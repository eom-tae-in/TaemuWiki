package exercise.dsl

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DslTest {
    @Test
    fun buildsNestedValues() {
        val lunch = survey("점심") {
            question("무엇을 먹을까요?") {
                choice("김밥")
                choice("라면")
            }
        }
        assertEquals(Survey("점심", listOf(Question("무엇을 먹을까요?", listOf("김밥", "라면")))), lunch)
        assertEquals(Survey("빈 설문", emptyList()), survey("빈 설문") { })
    }

    @Test
    fun plusAddsChoice() {
        val question = survey("점심") { question("음료는요?") { +"물"; +"차" } }.questions.single()
        assertEquals(listOf("물", "차"), question.choices)
    }

    @Test
    fun scaleMakesNumberedChoices() {
        val spicy = survey("점심") { "매운 정도" scale 1..5 }.questions.single()
        assertEquals(Question("매운 정도", listOf("1", "2", "3", "4", "5")), spicy)
    }

    @Test
    fun repeatedChoiceStopsRightThere() {
        val after = mutableListOf<String>()
        val failure = assertFailsWith<IllegalArgumentException> {
            survey("점심") {
                question("음료는요?") {
                    choice("물")
                    choice("물")
                    after += "여기까지 오면 안 돼요"
                }
            }
        }
        assertTrue(after.isEmpty())
        assertContains(failure.message.orEmpty(), "물")
    }

    @Test
    fun tooFewChoicesNamesTheQuestion() {
        val failure = assertFailsWith<IllegalArgumentException> {
            survey("점심") { question("음료는요?") { choice("물") } }
        }
        assertContains(failure.message.orEmpty(), "음료는요?")
    }

    @Test
    fun buildersShareOneDslMarker() {
        val marker = SurveyDsl::class.java
        assertTrue(SurveyBuilder::class.java.isAnnotationPresent(marker), "SurveyBuilder에 @SurveyDsl이 없어요")
        assertTrue(QuestionBuilder::class.java.isAnnotationPresent(marker), "QuestionBuilder에 @SurveyDsl이 없어요")
        val compiled = marker.getResourceAsStream("SurveyDsl.class")!!.use { it.readBytes() }
        assertContains(compiled.toString(Charsets.ISO_8859_1), "kotlin/DslMarker", message = "SurveyDsl에 @DslMarker가 없어요")
    }

    @Test
    fun finishedSurveyDoesNotChange() {
        lateinit var leakedSurvey: SurveyBuilder
        lateinit var leakedQuestion: QuestionBuilder
        val finished = survey("점심") {
            leakedSurvey = this
            question("음료는요?") {
                leakedQuestion = this
                choice("물")
                choice("차")
            }
        }
        leakedQuestion.choice("커피")
        leakedSurvey.question("후식은요?") { choice("떡"); choice("귤") }
        assertEquals(listOf(Question("음료는요?", listOf("물", "차"))), finished.questions)
    }
}
