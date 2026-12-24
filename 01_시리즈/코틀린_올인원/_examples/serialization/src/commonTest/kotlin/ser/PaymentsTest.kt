package ser

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PaymentsTest {
    @Test
    fun declaredTypeDecides() {
        // region declared-type
        val card = CardPayment(5000, "1234")

        assertEquals("""{"amount":5000,"last4":"1234"}""", Json.encodeToString(card))
        assertEquals("""{"type":"card","amount":5000,"last4":"1234"}""", Json.encodeToString<Payment>(card))
        // endregion
        assertFailsWith<SerializationException> { Json.decodeFromString<Payment>(Json.encodeToString(card)) }
    }

    @Test
    fun mixedList() {
        // region list
        val today: List<Payment> = listOf(CashPayment(3000), FreePayment)
        val text = Json.encodeToString(today)

        assertEquals("""[{"type":"cash","amount":3000},{"type":"free"}]""", text)
        assertEquals(today, Json.decodeFromString<List<Payment>>(text))
        // endregion
    }

    @Test
    fun unknownTypeFails() {
        assertFailsWith<SerializationException> {
            Json.decodeFromString<Payment>("""{"type":"bitcoin","amount":5000}""")
        }
    }

    @Test
    fun openTypesNeedModule() {
        // region open
        val wallet = Wallet(listOf(RateCoupon(10)))

        assertFailsWith<SerializationException> { Json.encodeToString(wallet) }
        assertEquals("""{"coupons":[{"type":"rate","percent":10}]}""", couponJson.encodeToString(wallet))
        // endregion

        // region unknown
        val fromNewServer = """{"coupons":[{"type":"gift","menu":"쿠키"}]}"""
        assertEquals(Wallet(listOf(UnknownCoupon("gift"))), couponJson.decodeFromString(fromNewServer))
        // endregion
    }
}
