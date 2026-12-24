package cases

import coupon.Coupon
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import receipt.ReceiptPrinter
import receipt.ThinReceiptPrinter
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LabelBookTest {
    // region far-away
    @Test
    fun breaksFarFromTheDoor() {
        val book = LabelBook(listOf(1, 2, 7))   // 아침: 아무 일도 없다
        assertEquals("[연남동]", book.label(1))
        val failure = assertFailsWith<NullPointerException> { book.label(7) }
        assertTrue(failure.stackTrace.none { "LegacyMembers" in it.className })
    }
    // endregion

    // region at-the-door
    @Test
    fun missingAddressIsKnownInTheMorning() {
        val book = SafeLabelBook(listOf(1, 2, 7))
        assertEquals(listOf(7L), book.missing)
        assertEquals("[주소 확인]", book.label(7))
    }
    // endregion
}

class DiscountTest {
    // region every-child
    @Test
    fun everyDiscountCanBeMade() {
        val makers = listOf(::CheckedMorning, ::CheckedLunch)
        for (make in makers) assertTrue(make().percent in 0..100)
    }
    // endregion

    @Test
    fun getterSurvivesButFieldDoesNot() {
        assertEquals(4_500, MorningDiscount().apply(5_000))
        val failure = assertFailsWith<NullPointerException> { LunchDiscount() }
        assertContains(failure.message.orEmpty(), "parameter <this>")
    }

    @Test
    fun checkSeesZeroNotTheRealValue() {
        assertEquals(200, Mistyped().percent)
        assertFailsWith<IllegalArgumentException> { CheckedMistyped() }
    }
}

class DailyStatsTest {
    private val sales = Sales(
        menus = IntArray(100_000) { it % 300 },
        prices = IntArray(100_000) { 3_000 + it % 7 * 500 },
        menuCount = 300,
    )

    // region budget
    @Test
    fun statsStayWithinTheBudget() {
        bestTotalUnboxed(sales) // 처음 한 번은 클래스를 읽느라 더 든다
        val used = allocatedBytes { bestTotalUnboxed(sales) }
        assertTrue(used < 10_000, "만든 객체: $used 바이트")
    }
    // endregion

    @Test
    fun sameAnswerButManyObjects() {
        assertEquals(bestTotal(sales), bestTotalUnboxed(sales))
        assertTrue(allocatedBytes { bestTotal(sales) } > 1_000_000)
        assertTrue(allocatedBytes { BoxingPlaces.list(1_000) } > 3 * allocatedBytes { BoxingPlaces.intArray(1_000) })
    }
}

class CouponApiTest {
    @Test
    fun onlyTheModuleWithoutPluginFails() {
        assertEquals("""{"id":1,"menu":"라떼"}""", receiptJson(Receipt(1, "라떼")))
        val failure = assertFailsWith<SerializationException> { couponJson(Coupon("MORNING", 10)) }
        assertContains(failure.message.orEmpty(), "serialization compiler plugin is applied")
        assertFailsWith<SerializationException> { couponListJson(listOf(Coupon("MORNING", 10))) }
        assertEquals("""{"code":"MORNING","percent":10}""", fixedCouponJson(coupon.fixed.Coupon("MORNING", 10)))
    }

    // region compile-time
    /** 플러그인이 빠진 모듈의 타입은 여기서 컴파일되지 않는다 */
    @Test
    fun everythingWeSendHasSerializer() {
        val sent: List<KSerializer<*>> = listOf(
            Receipt.serializer(),
            coupon.fixed.Coupon.serializer(),
        )
        assertEquals(2, sent.size)
    }
    // endregion
}

class PriceTest {
    // region screen-and-receipt
    @Test
    fun screenAndReceiptDisagree() {
        assertEquals("할인가 4090원", screenLine(4_550))
        assertEquals("할인가 4095원", ReceiptPrinter(4_550).line())   // 1.0의 몸이 남아 있다
        assertEquals("할인가 4090원", ThinReceiptPrinter(4_550).line())
    }
    // endregion
}
