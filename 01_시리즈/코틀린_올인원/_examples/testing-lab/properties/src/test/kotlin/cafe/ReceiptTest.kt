package cafe

import kotlin.test.Test

class ReceiptTest {
    // region receipt-test
    @Test
    fun receiptLooksTheSame() = assertSnapshot("receipt", receipt(listOf("라떼" to 4_500, "모카" to 5_000)))
    // endregion
}
