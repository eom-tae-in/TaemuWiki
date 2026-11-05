package exercise.nullsafety

import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NullSafetyTest {
    @Test
    fun initialOfName() {
        assertEquals("K", initial("kim"))
        assertEquals("하", initial("하나"))
        assertEquals("?", initial(null))
        assertEquals("?", initial("   "))
        assertEquals("L", initial("  lee"))
    }

    @Test
    fun areaOfShapes() {
        assertEquals(PI * 4, area(Circle(2.0)))
        assertEquals(6.0, area(Rect(2.0, 3.0)))
        assertNull(area("원"))
        assertNull(area(null))
    }

    @Test
    fun payableWithAndWithoutCoupon() {
        assertEquals(9000, payable(Cart(Coupon(10), 10_000)))
        assertEquals(10_000, payable(Cart(null, 10_000)))
        assertEquals(669, payable(Cart(Coupon(33), 999)))   // 999 × 67 / 100 = 669.33 → 669
    }

    @Test
    fun parsePorts() {
        assertEquals(8080, parsePort("8080"))
        assertEquals(443, parsePort(" 443 "))
        assertNull(parsePort(null))
        assertNull(parsePort(""))
        assertNull(parsePort("http"))
        assertNull(parsePort("0"))
        assertNull(parsePort("70000"))
    }
}
