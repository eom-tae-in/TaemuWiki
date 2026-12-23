package core.failures

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FailuresTest {
    @Test
    fun firstMatchingCatchWins() {
        assertEquals("20살", describeAge("20"))
        assertEquals("숫자가 아니에요", describeAge("스물"))
        assertEquals("안 되는 값이에요. 나이는 0 이상이에요: -1", describeAge("-1"))
    }

    @Test
    fun unwindingRunsFinallyOnTheWay() {
        val failed = mutableListOf<String>()
        assertEquals("주문 실패", openShop(0, failed))
        assertEquals(listOf("가게 열기", "주문 받기", "원두 확인", "주문대 치우기", "잡음: 원두가 없어요", "가게 닫기"), failed)
        val served = mutableListOf<String>()
        assertEquals("커피", openShop(1, served))
        assertEquals(listOf("가게 열기", "주문 받기", "원두 확인", "건네주기", "주문대 치우기", "가게 닫기"), served)
    }

    @Test
    fun customExceptionKeepsCause() {
        val error = assertFailsWith<OrderFailedException> { placeOrder(7, "둘") }
        assertEquals(7, error.orderId)
        assertEquals("주문 7 실패", error.message)
        assertIs<NumberFormatException>(error.cause)
        assertEquals(1, finallyDoesNotChangeResult())
    }

    @Test
    fun exceptionFamily() {
        assertEquals("NumberFormatException", familyOf(assertFailsWith<Throwable> { "x".toInt() }))
        assertEquals("RuntimeException", familyOf(IllegalStateException()))
        assertEquals("Exception", familyOf(BrokenFormatException("")))
        assertEquals("Error 쪽", familyOf(NotImplementedError()))
    }

    @Test
    fun lambdaCanThrowFreely() {
        assertEquals(listOf("1", "2"), valuesOf(listOf("a=1", "b=2")))
        assertEquals("=가 없어요: b", assertFailsWith<BrokenFormatException> { valuesOf(listOf("a=1", "b")) }.message)
        assertFailsWith<BrokenFormatException> { ConfigReader().read("x") }
    }

    @Test
    fun preconditionsTellWhoIsWrong() {
        val wallet = Wallet(1_000)
        assertEquals("쓸 금액은 0보다 커야 해요: 0", assertFailsWith<IllegalArgumentException> { wallet.spend(0) }.message)
        assertEquals("잔액이 모자라요: 1000 < 2000", assertFailsWith<IllegalStateException> { wallet.spend(2_000) }.message)
        wallet.spend(300)
        assertEquals(700, wallet.balance)
        wallet.lock()
        assertEquals("잠긴 지갑이에요", assertFailsWith<IllegalStateException> { wallet.spend(1) }.message)
        assertFailsWith<IllegalArgumentException> { Wallet(-1) }
    }

    @Test
    fun nothingFunctions() {
        assertEquals(2, nameLength("다온"))
        assertFailsWith<IllegalArgumentException> { nameLength(null) }
        assertEquals("모르는 지역이에요: 달", assertFailsWith<IllegalStateException> { shippingFee("달") }.message)
        assertEquals("HI", shout("hi"))
        assertEquals("안녕", firstWord("안녕 코틀린"))
        assertEquals("An operation is not implemented: 주문 3 환불은 아직이에요", assertFailsWith<NotImplementedError> { refund(3) }.message)
        assertEquals("Failed requirement.", assertFailsWith<IllegalArgumentException> { require(false) }.message)
        assertEquals("Check failed.", assertFailsWith<IllegalStateException> { check(false) }.message)
    }

    @Test
    fun messageIsMadeOnlyOnFailure() {
        val log = mutableListOf<String>()
        checkAll(listOf(1), log)
        assertEquals(emptyList(), log)
        assertFailsWith<IllegalArgumentException> { checkAll(emptyList(), log) }
        assertEquals(listOf("메시지 만들기"), log)
    }

    @Test
    fun useClosesEitherWay() {
        val good = mutableListOf<String>()
        assertEquals(2, fill(2, good))
        assertEquals(listOf("찬물 열기", "찬물 2 잔", "찬물 닫기"), good)
        val bad = mutableListOf<String>()
        assertFailsWith<IllegalArgumentException> { fill(9, bad) }
        assertEquals(listOf("찬물 열기", "찬물 닫기"), bad)
        val byHand = mutableListOf<String>()
        fillByHand(2, byHand)
        assertEquals(good, byHand)
    }

    @Test
    fun resourcesCloseInReverse() {
        val log = mutableListOf<String>()
        assertEquals(3, mix(log))
        assertEquals(listOf("찬물 열기", "더운물 열기", "찬물 1 잔", "더운물 2 잔", "더운물 닫기", "찬물 닫기"), log)
        val lent = mutableListOf<String>()
        borrowed(lent).use { lent += "씀" }
        assertEquals(listOf("빌림", "씀", "돌려줌"), lent)
    }

    @Test
    fun closeFailureIsSuppressed() {
        val error = bothFail()
        assertIs<IllegalArgumentException>(error)
        assertEquals(listOf("안 닫혀요"), error.suppressedExceptions.map { it.message })
    }

    @Test
    fun lazyResultOutlivesResource() {
        assertEquals("이미 닫혔어요", assertFailsWith<IllegalStateException> { lazyLines().toList() }.message)
        assertEquals(listOf("가", "나"), readyLines())
        val none: Faucet? = null
        assertNull(none.use { it?.pour(1) })
    }

    @Test
    fun resultHoldsEither() {
        assertEquals(80, readPort(" 80 ").getOrNull())
        assertEquals(8080, portOrDefault("팔공"))
        assertEquals("포트 80", explainPort("80"))
        assertEquals("못 읽었어요 (NumberFormatException)", explainPort("팔공"))
        assertEquals("Success(80)", readPort("80").toString())
        assertEquals(Result.success(5_000), shareEach("10000", 2))
        assertEquals("사람이 없어요", shareEach("10000", 0).exceptionOrNull()?.message)
        assertEquals("밖으로 나왔어요", mapDoesNotCatch())
        assertEquals(1_500, priceOf("1500원").getOrNull())
        assertTrue(priceOf("천오백원").isFailure)
    }

    @Test
    fun runCatchingIsTooWide() {
        assertEquals("계속할게요 (CancellationException)", swallowsCancellation())
        assertTrue(swallowsUnfinished())
        assertFailsWith<CancellationException> { resultOf { throw CancellationException("그만") } }
        assertFailsWith<NotImplementedError> { resultOf { TODO() } }
        assertTrue(resultOf { "x".toInt() }.isFailure)
        assertEquals(3, resultOf { 3 }.getOrNull())
    }

    @Test
    fun modeledErrors() {
        val shelf = Shelf(mutableMapOf("빵" to 3))
        assertEquals("꺼냈어요. 1개 남았어요", answer(shelf.take("빵", 2)))
        assertEquals("빵: 1개뿐이에요", answer(shelf.take("빵", 2)))
        assertEquals("우유: 없는 물건이에요", answer(shelf.take("우유", 1)))
        assertNull(shelf.countOrNull("우유"))
        assertFailsWith<IllegalArgumentException> { shelf.take("빵", 0) }
    }

    @Test
    fun boundaryTurnsExceptionsIntoValues() {
        assertEquals(PriceLookup.Found(300), lookUp({ "300" }, "빵"))
        assertEquals(PriceLookup.Broken("<html>"), lookUp({ "<html>" }, "빵"))
        assertEquals(PriceLookup.Offline, lookUp({ throw NetworkDownException() }, "빵"))
        val members = MemberDirectory(mapOf(1 to "다온"))
        assertNull(members.findOrNull(2))
        assertEquals("회원이 없어요: 2", assertFailsWith<NoSuchElementException> { members.get(2) }.message)
    }

    @Test
    fun antiPatterns() {
        assertEquals(3, totalSwallowing(listOf("1", "둘", "2")))
        assertEquals(Total(3, listOf("둘")), totalReporting(listOf("1", "둘", "2")))
        assertEquals(1, indexByException(listOf("가", "나"), "나"))
        assertEquals(-1, indexByException(listOf("가", "나"), "다"))
        assertEquals(-1, indexPlainly(listOf("가", "나"), "다"))
        assertNull(assertFailsWith<SaveFailedException> { saveLosingCause("x") }.cause)
        assertIs<NumberFormatException>(assertFailsWith<SaveFailedException> { saveKeepingCause("x") }.cause)
        val coupons = mapOf("봄" to Coupon(10))
        assertEquals(900, discount(1_000, coupons, "봄"))
        assertEquals(1_000, discount(1_000, coupons, "겨울"))
        assertEquals(1_000, discountHidingBug(1_000, coupons, "겨울"))
    }

    @Test
    fun reviewQuiz() {
        val log = mutableListOf<String>()
        assertEquals(4, quizOrder(log))
        assertEquals(listOf("찬물 열기", "찬물 1 잔", "찬물 닫기", "잡음", "끝"), log)
        assertEquals(listOf<Any?>(14, null, 0, true), quizResults())
    }

    @Test
    fun reviewImport() {
        val result = importSales { LineSource(listOf("빵, 2", "우유", "치즈, 둘", "사과, 0", "빵, 1")) }
        assertEquals(listOf(SaleLine("빵", 2), SaleLine("빵", 1)), result.sales)
        assertEquals(
            """
            2줄을 읽었어요. 모두 3개
            2번째 줄: 칸이 1개예요
            3번째 줄: 개수가 숫자가 아니에요: 둘
            4번째 줄: 개수는 1 이상이어야 해요: 0

            """.trimIndent(),
            report(result),
        )
    }
}
