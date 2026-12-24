package cafe

import masking.mask
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MaskingTest {
    private val guest = Guest("콩이", "010-1234-5678", 1999)

    @Test
    fun `1 - 가리면 길이도 안 보인다`() {
        assertEquals("***", mask("콩"))
        assertEquals("***", mask("010-1234-5678"))
    }

    @Test
    fun `2 - 비밀이 있는 클래스에 safeText가 생긴다`() {
        val safeText = assertNotNull(generated("Guest"), "Guest.safeText()가 아직 없어요")
        assertEquals("Guest(name=콩이, phone=***, birthYear=***)", safeText(null, guest))
    }

    @Test
    fun `2 - 비밀이 없는 클래스에는 안 생긴다`() {
        assertNotNull(generated("Guest"), "Guest.safeText()가 아직 없어요")
        assertNull(generated("Coffee"))
    }

    @Test
    fun `2 - 물려받은 비밀도 가린다`() {
        val safeText = assertNotNull(generated("Staff"), "Staff.safeText()가 아직 없어요")
        val text = safeText(null, Staff(3_000_000, "010-1234-5678")) as String
        assertContains(text, "phone=***")
        assertContains(text, "pay=***")
    }

    @Test
    fun `2 - 부모가 여럿이면 하나만 표시해도 가린다`() {
        val supplier = assertNotNull(generated("Supplier"), "Supplier.safeText()가 아직 없어요")
        assertEquals("Supplier(price=***, phone=***)", supplier(null, Supplier(4_500, "010-1234-5678")))
        val driver = assertNotNull(generated("Driver"), "Driver.safeText()가 아직 없어요")
        assertEquals("Driver(pay=***, phone=***)", driver(null, Driver(3_000_000, "010-1234-5678")))
    }

    @Test
    fun `3 - 무심코 찍어도 가려진다`() {
        assertEquals("Guest(name=콩이, phone=***, birthYear=***)", "$guest")
    }

    @Test
    fun `3 - 가리는 것은 글자뿐이다`() {
        assertEquals("Guest(name=콩이, phone=***, birthYear=***)", "$guest")
        assertEquals("010-1234-5678", guest.phone)
        assertEquals(guest, guest.copy())
        assertEquals("Coffee(name=라떼, price=4500)", "${Coffee("라떼", 4500)}")
    }

    @Test
    fun `3 - 표시를 빠뜨리고 덮어써도 가린다`() {
        assertEquals("Courier(name=콩이, phone=***)", "${Courier("콩이", "010-1234-5678")}")
        assertEquals("Partner(phone=***)", "${Partner("010-1234-5678")}")
    }

    @Test
    fun `3 - 직접 적은 toString은 그대로다`() {
        assertEquals("Guest(name=콩이, phone=***, birthYear=***)", "$guest")
        assertEquals("카드 끝자리 5678", "${Card("1234-5678")}")
    }

    @Test
    fun `4 - 끝의 몇 글자를 남긴다`() {
        val keepLast = assertNotNull(maskKeeping(), "mask(text, keep)이 아직 없어요")
        assertEquals("***5678", keepLast(null, "010-1234-5678", 4))
        assertEquals("***", keepLast(null, "010-1234-5678", 0))
        assertEquals("***", keepLast(null, "5678", 4))
        val failure = assertFailsWith<InvocationTargetException> { keepLast(null, "5678", -1) }
        assertEquals(IllegalArgumentException::class, failure.targetException::class)
    }

    @Test
    fun `4 - 1점0으로 컴파일한 앱이 찾는 mask가 남아 있다`() {
        assertNotNull(maskKeeping(), "mask(text, keep)이 아직 없어요")
        val old = Class.forName("masking.MaskingKt").getMethod("mask", String::class.java)
        assertEquals("***", old(null, "010-1234-5678"))
    }

    private fun generated(type: String): Method? = runCatching {
        Class.forName("cafe.${type}SafeTextKt").getMethod("safeText", Class.forName("cafe.$type"))
    }.getOrNull()

    private fun maskKeeping(): Method? = runCatching {
        Class.forName("masking.MaskingKt").getMethod("mask", String::class.java, Int::class.java)
    }.getOrNull()
}
