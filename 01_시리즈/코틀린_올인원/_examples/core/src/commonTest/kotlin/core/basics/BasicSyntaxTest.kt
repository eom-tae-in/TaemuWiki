package core.basics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgramStructureTest {
    @Test
    fun aLineThatStartsWithPlusIsASeparateExpression() {
        assertEquals(1_500, operatorAtTheEnd())
        assertEquals(1_000, operatorAtTheStart())
    }

    @Test
    fun discountDropsFractions() {
        assertEquals(9_000, discounted(10_000, 10))
        assertEquals(669, discounted(999, 33))
    }
}

class ValVarTest {
    @Test
    fun varAccumulates() = assertEquals(9_000, cartTotal())

    @Test
    fun deferredValueIsDecidedOnce() {
        for (total in listOf(0, 29_999, 30_000)) {
            assertEquals(shippingLabel(total), shippingLabelShort(total))
        }
        assertEquals("배송비 3000원", shippingLabel(29_999))
        assertEquals("배송비 0원", shippingLabel(30_000))
    }

    @Test
    fun readOnlyViewSeesChangesButCopyDoesNot() {
        assertEquals(listOf("라테", "쿠키"), viewAfterAdding())
        assertEquals(listOf("라테"), copyAfterAdding())
    }

    @Test
    fun valWithGetterCanReturnDifferentValues() = assertEquals(Pair(1, 2), readTwice(Clock(listOf(1, 2))))

    @Test
    fun varAndValVersionsAgree() {
        for (points in listOf(0, 999, 1_000, 4_999, 5_000)) {
            assertEquals(membershipWithVar(points), membershipWithVal(points))
        }
        assertEquals("최우수", membershipWithVal(5_000))
    }

    @Test
    fun quiz() = assertEquals("[1, 2, 3] / [9, 10]", valQuiz())
}

class BasicTypesTest {
    @Test
    fun literalsHaveTypes() = assertEquals(
        listOf("Int", "Long", "Long", "Double", "Float", "Char", "String", "Boolean", "UInt"),
        literalTypes(),
    )

    @Test
    fun conversionsLoseInformation() {
        assertEquals(4.5, wonToThousands(4_500))
        assertEquals(Pair(2, 3), droppedAndRounded(2.7))
        assertEquals(Pair(-2, -3), droppedAndRounded(-2.7))
        assertEquals(44, squeezedIntoByte(300))
        assertEquals(-126, squeezedIntoByte(130))
    }

    @Test
    fun mixedExpressionsWiden() = assertEquals(listOf("Long", "Double", "Int", "Char"), mixedTypes())

    @Test
    fun parsingMayFail() {
        assertEquals(3, parseQuantity(" 3 "))
        assertNull(parseQuantity("세 개"))
        assertNull(parseQuantity("3.0"))
        assertNull(parseQuantity("3000000000"))
    }

    @Test
    fun charIsNotANumber() {
        assertEquals('B', nextLetter('A'))
        assertEquals('각', nextLetter('가'))
        assertEquals(55, digitByCode('7'))
        assertEquals(7, digitByValue('7'))
    }

    @Test
    fun unsignedReadsTheSameBitsDifferently() {
        assertEquals(Pair(-1, 255.toUByte()), signedAndUnsigned(-1))
        assertEquals(UInt.MAX_VALUE, belowZero(0u))
        assertEquals("4294967295", belowZero(0u).toString())
    }

    @Test
    fun divisionHappensBeforeConversion() {
        assertEquals(2.0, wrongAverage(5, 2))
        assertEquals(2.5, average(5, 2))
    }

    @Test
    fun intOverflowHappensBeforeConversionToLong() {
        assertEquals(-1_294_967_296, literalProduct())
        assertEquals(-1_294_967_296, convertedTooLate(100_000_000, 30))
        assertEquals(3_000_000_000, convertedFirst(100_000_000, 30))
    }
}

class StringsTest {
    @Test
    fun operationsReturnNewStrings() {
        assertEquals(Pair("hello", "HELLO"), originalAndLoud())
        assertEquals("  민지 ", forgottenResult())
        assertEquals("민지", keptResult())
    }

    @Test
    fun templates() = assertEquals("민지님의 점수는 850점, 다음 등급까지 150점", memberLine(Member("민지", 850)))

    @Test
    fun escapeSequencesAreOneCharacter() {
        val (lines, tab, quotes, dollar, backslash) = escapes()
        assertEquals(listOf("첫째 줄", "둘째 줄"), lines.lines())
        assertEquals(5, tab.length)
        assertEquals('"', quotes[3])
        assertEquals("가격은 $" + "5", dollar)
        assertEquals(8, backslash.length)
    }

    @Test
    fun indentationIsTrimmed() {
        assertEquals("민지 님께\n\n  장소: 2층 회의실\n  시간: 오후 3시", invitation("민지"))
        assertEquals("오늘의 메뉴\n  - 라테\n  - 쿠키", menu())
    }

    @Test
    fun twoDollarsInterpolate() {
        assertEquals(
            "{\n  \"\$schema\": \"https://json-schema.org/draft/2020-12/schema\",\n  \"title\": \"주문\"\n}",
            schema("주문"),
        )
    }

    @Test
    fun building() {
        assertEquals("1. 라테\n2. 쿠키", numbered(listOf("라테", "쿠키")))
        assertEquals(numbered(listOf("라테", "쿠키")), numberedShort(listOf("라테", "쿠키")))
        assertEquals("", numbered(emptyList()))
    }

    @Test
    fun takingPieces() = assertEquals(listOf("2026", "23", "2026/12/23", "2", "2026.12.23"), pieces())
}

class OperatorsTest {
    @Test
    fun divisionAndRemainder() {
        assertEquals(Pair(3, 1), split(10, 3))
        assertEquals(6, weekdayAfter(1, -2))
        assertEquals(-1, weekdayWithRem(1, -2))
        assertEquals(weekdayAfter(1, 10), weekdayWithRem(1, 10))
    }

    @Test
    fun incrementPosition() = assertEquals(listOf(5, 7, 7), prefixAndPostfix())

    @Test
    fun doubleAmpersandSkipsTheRightSide() {
        assertEquals(listOf("로그인"), calledWithAnd(false))
        assertEquals(listOf("로그인", "권한"), calledWithAnd(true))
        assertEquals(listOf("로그인", "권한"), calledWithAndFunction(false))
    }

    @Test
    fun permissionBits() {
        val readOnly = READ
        assertFalse(canWrite(readOnly))
        assertTrue(canWrite(grant(readOnly, WRITE)))
        assertEquals(READ or DELETE, revoke(READ or WRITE or DELETE, WRITE))
        assertEquals("101", revoke(0b111, WRITE).toString(2))
    }

    @Test
    fun precedenceOfOperators() {
        assertEquals(listOf(14, 20, 8, 5, -3), precedence())
        assertEquals(0..4, rangeEnd(5))
    }

    @Test
    fun elvisBindsLaterThanPlus() {
        assertEquals(3, nextCountWrong(3))
        assertEquals(4, nextCount(3))
        assertEquals(1, nextCount(null))
        val total: Int? = 5
        assertEquals(5, total ?: 0 * 2)
    }

    @Test
    fun remainderFollowsDividendAndModFollowsDivisor() {
        assertEquals(listOf(2, -2, 3), listOf(17 % 5, -17 % 5, (-17).mod(5)))
        assertEquals(4, weekdayAfter(1, 10))
    }

    @Test
    fun structuralAndReferentialEquality() {
        assertEquals(listOf(true, false, true), equalityOfLists())
        assertEquals(listOf(false, false), equalityOfPlainClass())
    }
}

class BranchesTest {
    @Test
    fun ifGivesAValue() {
        assertEquals(8_000, ticketPrice(18))
        assertEquals(12_000, ticketPrice(19))
        val notices = mutableListOf<String>()
        assertEquals(8_000, ticketPriceWithNotice(10, notices))
        assertEquals(12_000, ticketPriceWithNotice(30, notices))
        assertEquals(1, notices.size)
    }

    @Test
    fun seasons() {
        val expected = listOf("겨울", "겨울", "봄", "봄", "봄", "여름", "여름", "여름", "가을", "가을", "가을", "겨울")
        assertEquals(expected, (1..12).map { season(it) })
        assertEquals("없는 달: 13", season(13))
    }

    @Test
    fun typesInBranches() {
        assertEquals("값이 없음", describe(null))
        assertEquals("글자 2개", describe("라테"))
        assertEquals("원소 3개", describe(listOf(1, 2, 3)))
        assertEquals("그 밖의 값", describe(3))
    }

    @Test
    fun firstMatchingBranchWins() {
        assertEquals("A", grade(95))
        assertEquals("B", gradeInWrongOrder(95))
    }

    @Test
    fun subjectVariable() {
        assertEquals("숫자가 아님", parsedLabel("셋"))
        assertEquals("영", parsedLabel("0"))
        assertEquals("두 배는 42", parsedLabel("21"))
    }

    @Test
    fun guards() {
        assertEquals("카드로 결제했어요", payWith(Card(true), 5_000))
        assertEquals("카드가 거절됐어요", payWith(Card(false), 5_000))
        assertEquals("2000원이 모자라요", payWith(Cash(3_000), 5_000))
        assertEquals("거스름돈 5000원", payWith(Cash(10_000), 5_000))
    }

    @Test
    fun elseTakesTheRestOfTheExpression() {
        assertEquals(0, deliveryWrong(isMember = true, wrapping = 500))
        assertEquals(500, delivery(isMember = true, wrapping = 500))
        assertEquals(delivery(false, 500), deliveryWrong(false, 500))
    }

    @Test
    fun rolesAreCovered() {
        assertEquals(listOf("관리 화면", "내 화면", "둘러보기"), Role.entries.map { homeMenu(it) })
        assertEquals(listOf("모든 글 고치기", "내 글 고치기", "로그인이 필요해요"), Role.entries.map { editMenu(it) })
    }
}

class LoopsTest {
    @Test
    fun sums() {
        assertEquals(15, sumTo(5))
        assertEquals(0, sumTo(0))
    }

    @Test
    fun rangeContents() {
        val ranges = ranges()
        assertEquals(listOf(1, 2, 3, 4, 5), ranges["1..5"])
        assertEquals(listOf(1, 2, 3, 4), ranges["1..<5"])
        assertEquals(listOf(5, 4, 3, 2, 1), ranges["5 downTo 1"])
        assertEquals(listOf(1, 5, 9), ranges["1..10 step 4"])
        assertEquals(listOf(10, 6, 2), ranges["10 downTo 1 step 4"])
        assertEquals(emptyList(), ranges["5..1"])
        assertEquals(9, lastOfProgression())
    }

    @Test
    fun lineNumbers() = assertEquals(listOf("1: 가", "2: 나"), numberedLines(listOf("가", "나")))

    @Test
    fun rangeIsEvaluatedOnce() = assertEquals(3, rangeIsReadOnce())

    @Test
    fun whileLoops() {
        assertEquals(4, weeksToSave(goal = 10_000, weekly = 3_000))
        assertEquals(0, weeksToSave(goal = 0, weekly = 3_000))
        assertEquals(3, askUntilNumber(listOf("음", "셋", "3", "4").iterator()))
    }

    @Test
    fun membership() {
        assertTrue(isWorkingHour(9))
        assertFalse(isWorkingHour(18))
        assertTrue(isPassingScore(60.0))
        assertFalse(isPassingScore(59.9))
    }

    @Test
    fun filterInsteadOfRemoving() = assertEquals(listOf("코틀린"), removeShortNames(listOf("자바", "코틀린")))
}

class JumpsTest {
    @Test
    fun breakAndContinue() {
        assertEquals(30, sumUntilStop(listOf("10", "빈칸", "20", "끝", "100")))
        assertEquals(30, totalOfValid(listOf("10", "빈칸", "20", "끝", "100")))
    }

    @Test
    fun labelsAndReturnAgree() {
        val numbers = listOf(1, 5, 7, 3)
        for (target in 0..13) {
            assertEquals(firstPairWithReturn(numbers, target), firstPairWithSum(numbers, target))
        }
        assertEquals(Pair(0, 2), firstPairWithSum(numbers, 8))
        assertNull(firstPairWithSum(numbers, 100))
    }

    @Test
    fun outerLoopMustAlsoStop() {
        assertEquals(Pair(0, 1), firstPairWithSum(listOf(1, 5, 3, 3), 6))
        assertEquals(0, sumUntilStop(listOf("끝", "10")))
    }

    @Test
    fun returnsFromLambdas() {
        assertEquals(listOf(1, 2, 4), skipThree(listOf(1, 2, 3, 4)))
        assertEquals(listOf(1, 2), stopAtThree(listOf(1, 2, 3, 4)))
        assertEquals(listOf(1, 2, 100), stopAtThree(listOf(1, 2)))
    }

    @Test
    fun continueInDoWhileStillChecksTheCondition() = assertEquals(3, roundsWithContinue())
}

class ReviewQuizTest {
    @Test
    fun answers() {
        assertEquals("3개, 평균 1333원", quizMixed())
        assertEquals(listOf("짝수", "짝수", "홀수", "음수"), listOf(12, -4, 7, -3).map { quizOrder(it) })
        assertEquals("10 4", quizLoop())
    }

    @Test
    fun report() {
        val sales = listOf(Sale("라테", 4_500, 2), Sale("쿠키", 2_000, 0), Sale("케이크", 6_000, 1))
        assertEquals("1. 라테 9000원\n3. 케이크 6000원\n합계 15000원, 절반 넘음", salesReport(sales, goal = 20_000))
        assertEquals("합계 0원, 더 힘내요", salesReport(emptyList(), goal = 100))
    }
}
