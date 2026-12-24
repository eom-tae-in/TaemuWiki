package cafe

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParameterizedDemoTest {
    // region csv
    @ParameterizedTest
    @CsvSource("0, 3000", "29999, 3000", "30000, 0")
    fun feeDependsOnTotal(total: Int, fee: Int) {
        assertEquals(fee, shippingFee(total))
    }
    // endregion

    // region enum
    @ParameterizedTest
    @EnumSource
    fun everySizeHasPrice(size: Size) {
        assertTrue(latte(size) in 4_500..6_000)
    }
    // endregion

    // region method
    @ParameterizedTest
    @MethodSource("carts")
    fun countsMenus(menus: List<String>, size: Int) {
        val cart = Cart().apply { menus.forEach(::add) }
        assertEquals(size, cart.size)
    }

    companion object {
        @JvmStatic
        fun carts() = listOf(
            arguments(emptyList<String>(), 0),
            arguments(listOf("라떼", "라떼"), 2),
        )
    }
    // endregion
}
