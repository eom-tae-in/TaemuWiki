package core.functions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FunctionsTest {
    @Test
    fun functionBasics() {
        assertEquals(listOf(5_000, 2_500), listOf(deliveryFee(4, false), deliveryFee(4, true)))
        assertEquals(listOf<Any>(49, 3.5), listOf<Any>(square(7), half(7)))
        assertEquals("kotlin.Unit", unitIsAValue())
        val basket = Basket(1)
        addOne(basket)
        assertEquals(2, basket.count)
        assertEquals(17_000, summarize(listOf(5_000, 7_000), 4).total)
        assertEquals(OrderSummary(40_000, 0), summarize(listOf(40_000), 4))
        val account = Account(1_000)
        account.pay(400)
        assertEquals("잔액이 부족해요: 600", assertFailsWith<IllegalArgumentException> { account.pay(700) }.message)
    }

    @Test
    fun parameters() {
        assertEquals(
            listOf("따뜻한 라테, 보통, 샷 1", "따뜻한 라테, 큰 것, 샷 1", "차가운 라테, 보통, 샷 1", "따뜻한 모카, 보통, 샷 2"),
            coffeeCalls(),
        )
        assertEquals(listOf("다온: 1번", "하람: 77번", "지우: 2번"), issueThree())
        assertEquals(listOf("5 x 5", "5 x 3"), listOf(rectangle(5), rectangle(5, 3)))
        assertEquals(listOf("#코틀린", "#코틀린, #공부", "#기록 #여행 #제주 #바다", ""), varargCalls())
        assertEquals(listOf("제목만: 보고서", "보고서 3쪽"), overloadWins())
        assertEquals(listOf("amount", "from", "결과 7"), argumentOrder())
    }

    @Test
    fun localInfixTailrec() {
        assertEquals(listOf("이름이 비었어요", "이메일 모양이 아니에요"), checkSignUp(" ", "메일"))
        assertEquals(6, countFiles(Folder("집", 1, listOf(Folder("사진", 3), Folder("글", 0, listOf(Folder("옛글", 2)))))))
        assertEquals(listOf<Any>(2_500, listOf("회의", "점심"), Pair("언어", "코틀린")), infixCalls())
        assertEquals(listOf<Any>(32, 7, 20, 0..3), infixPrecedence())
        assertEquals(listOf(5_050L, 5_050L, 5_050L), listOf(sumTo(100), sumToTail(100), sumToLoop(100)))
        assertEquals(500_000_500_000, sumToTail(1_000_000))
    }

    @Test
    fun functionTypes() {
        assertEquals(listOf<Any>(42, "KOTLIN", 9), useValues())
        assertEquals(listOf(12_000, 15_000, 17_000), listOf("VIP", "일반", "손님").map { total(listOf(10_000, 5_000), priceRule(it)) })
        assertEquals(listOf(6, null), listOf(calculate(2, "x", 3), calculate(2, "/", 3)))
        assertEquals(false, DownloadButton().finish("a.png"))
        assertEquals(listOf(15, 3), addTwice())
        assertEquals(listOf<Any>(2, 6), substitution())
    }

    @Test
    fun lambdas() {
        assertEquals(List(5) { listOf(8, 12) }, shortening())
        assertEquals(listOf("70 불합격", "95 합격"), lastExpression())
        assertEquals(listOf<Any>(listOf("라테 4500", "모카 5000"), mapOf("라테" to 45, "모카" to 50), listOf("1. 가", "2. 나")), parameterShapes())
        assertEquals(listOf("두 배 6", "숫자 아님", "두 배 10"), labelReturn())
        assertEquals(labelReturn(), anonymousFunction())
        assertEquals(listOf(1, 1, 2), bracesTrap())
        assertEquals(listOf("청팀/다온", "백팀/하람", "백팀/지우"), nestedNames(listOf(Team("청팀", listOf("다온")), Team("백팀", listOf("하람", "지우")))))
    }

    @Test
    fun references() {
        assertEquals(List(2) { listOf(2, 4) }, basicReference())
        assertEquals(listOf<Any>(listOf("코틀린", "자바"), 1_200, Book("고", 200), true), kinds())
        assertEquals(listOf<Any>(true, listOf("인사", "질문")), boundReference())
        assertEquals(listOf("안녕, 다온", "반가워, 다온"), boundWhen())
        assertEquals(listOf("정수 3", "글자 가"), overloads())
        assertEquals(listOf("#여행", "#바다"), defaultArguments())
        assertEquals(listOf("돌", "바위", "nickname"), propertyReference())
    }

    @Test
    fun higherOrder() {
        assertEquals(listOf("볶음밥 볶기", "간 맞추기", "그릇에 담기", "완성: 매콤한 볶음밥"), dinner())
        assertEquals(listOf("낮잠", "택배 기사 맞이하기"), afternoon())
        assertEquals(listOf(0, 3), callCounts())
        assertEquals("자바", firstMatch(listOf("고", "자바", "코틀린")) { it.length > 1 })
        assertEquals(listOf(3, null), listOf(retry(5) { it == 3 }, retry(2) { it == 3 }))
        assertEquals(listOf<Any>(3, "홀수"), composed())
        val log = mutableListOf<String>()
        assertFailsWith<IllegalStateException> { logged("저장", log) { error("실패") } }
        assertEquals(42, logged("계산", log) { 42 })
        assertEquals(listOf("저장 시작", "저장 끝", "계산 시작", "계산 끝"), log)
        val sales = listOf(Sale("라테", 4_500, false), Sale("모카", 5_000, true), Sale("라테", 5_000, false))
        assertEquals(mapOf("라테" to 9_500), revenueByMenu(sales))
    }

    @Test
    fun funInterfaces() {
        assertEquals("10000 → 5000", halfPrice.preview(10_000))
        assertEquals(listOf(9_500, 9_500, 11_000), threeWays())
        assertEquals(false, canJoin("다온", "메일", { it.isNotBlank() }, { "@" in it }))
        assertEquals(listOf(false, true), removeByLambda())
    }

    @Test
    fun reviewQuiz() {
        assertEquals(listOf("[가]", "<가]", "[가!", "[가][나]"), quizCalls())
        assertEquals(listOf("받음", "사이", "실행", "실행"), quizWhen())
        assertEquals(listOf(3, 4), listOf(c(7), c(10)))
        assertEquals(listOf(-1, 3), quizReturn(listOf("", "코틀린")))
        assertEquals(
            listOf("창고 동파 주의", "주방 31도"),
            alerts(listOf(Reading("창고", -2), Reading("거실", 22), Reading("주방", 31))),
        )
        assertNull(firstMatch(emptyList<Int>()) { true })
    }
}
