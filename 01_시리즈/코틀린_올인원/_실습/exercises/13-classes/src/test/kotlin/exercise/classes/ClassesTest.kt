package exercise.classes

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassesTest {
    @Test
    fun walletKeepsItsRules() {
        assertFailsWith<IllegalArgumentException> { Wallet(-1) }
        val wallet = Wallet(1_000)
        assertTrue(wallet.pay(400))
        assertFalse(wallet.pay(700))
        assertEquals(600, wallet.balance)
        wallet.charge(100)
        assertEquals(700, wallet.balance)
        assertFailsWith<IllegalArgumentException> { wallet.charge(0) }
    }

    @Test
    fun walletBalanceCannotBeSetFromOutside() {
        assertTrue(Wallet::class.java.methods.none { it.name == "setBalance" })
    }

    @Test
    fun headerSeesTheRealTitle() {
        assertEquals("== 다온 님 ==", ProfilePage("다온").header)
    }

    @Test
    fun rangeIsAlwaysOrdered() {
        assertNull(Range.of(3, 1))
        val range = assertNotNull(Range.of(1, 3))
        assertEquals("Range(start=1, end=3)", range.toString())
        assertEquals(range, Range.of(1, 3))
        val constructor = Range::class.java.getDeclaredConstructor(Int::class.java, Int::class.java)
        assertTrue(Modifier.isPrivate(constructor.modifiers), "생성자가 열려 있어요")
        val copy = Range::class.java.declaredMethods.single { it.name == "copy" }
        assertTrue(Modifier.isPrivate(copy.modifiers), "copy가 열려 있어요")
    }

    @Test
    fun cupSizesHaveCodes() {
        assertEquals(listOf("S" to 0, "M" to 500, "L" to 1_000), CupSize.entries.map { it.code to it.extra })
        assertEquals(CupSize.LARGE, CupSize.fromCode("L"))
        assertNull(CupSize.fromCode("XL"))
    }

    @Test
    fun describeCoversEveryDelivery() {
        val deliveries = listOf(
            Delivery.Ready,
            Delivery.Shipping("한빛택배", 20),
            Delivery.Shipping("한빛택배", 5),
            Delivery.Done("문 앞"),
        )
        assertEquals(listOf("준비 중", "한빛택배, 20분 남음", "한빛택배, 곧 도착", "문 앞에 도착"), deliveries.map(::describe))
    }

    @Test
    fun unitsAreSeparateTypes() {
        assertEquals(12, metersPerSecond(Meters(100), Seconds(8)))
        assertNull(metersPerSecond(Meters(100), Seconds(0)))
        assertEquals("100m 8s", "${Meters(100)} ${Seconds(8)}")
        assertFailsWith<IllegalArgumentException> { Meters(-1) }
        assertFailsWith<IllegalArgumentException> { Seconds(-1) }
    }

    @Test
    fun sessionAsksTheClock() {
        val clock = object : Clock {
            var now = 100
            override fun nowMinutes(): Int = now
        }
        val session = Session(clock, limit = 30)
        clock.now = 129
        assertFalse(session.isExpired())
        session.touch()
        clock.now = 158
        assertFalse(session.isExpired())
        clock.now = 159
        assertTrue(session.isExpired())
    }
}
