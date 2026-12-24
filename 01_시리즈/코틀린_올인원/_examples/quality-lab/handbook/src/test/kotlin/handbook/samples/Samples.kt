package handbook.samples

import handbook.discount
import kotlin.test.Test
import kotlin.test.assertEquals

class Samples {
    @Test
    fun discountRunsAsDocumented() = discountSample()
}

// region sample
fun discountSample() {
    assertEquals(4_050, discount(price = 4_500, rate = 10))
}
// endregion
