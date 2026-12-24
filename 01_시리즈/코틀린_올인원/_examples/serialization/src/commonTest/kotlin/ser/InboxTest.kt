package ser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InboxTest {
    @Test
    fun goodNote() {
        // region good
        val text = """
            {"order_no": 12, "address": " 달빛로 3 ", "ordered_at": "2026-12-24T09:30:00Z",
             "payment": {"type": "card", "amount": 9000, "last4": "1234"}, "rider": "두리"}
        """
        assertEquals(Delivery(12, "달빛로 3", prepaid = true, memo = ""), deliveryFrom(text).getOrThrow())
        // endregion
    }

    @Test
    fun badNotes() {
        val payment = """{"type":"cash","amount":1}"""
        val time = "\"2026-12-24T09:30:00Z\""
        assertTrue(deliveryFrom("""{"order_no":1,"address":" ","ordered_at":$time,"payment":$payment}""").isFailure)
        assertTrue(deliveryFrom("""{"order_no":1,"address":"가","ordered_at":"어제","payment":$payment}""").isFailure)
        assertTrue(deliveryFrom("""{"order_no":1,"address":"가","ordered_at":$time,"payment":{"type":"iou"}}""").isFailure)
        assertTrue(deliveryFrom("안녕").isFailure)
    }
}
