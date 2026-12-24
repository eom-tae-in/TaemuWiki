package output

import kotlin.test.Test
import kotlin.test.assertEquals

class ShapesTest {
    private val latte = Menu("라떼", 5_000)

    @Test
    fun totals() {
        assertEquals(15_000, latte.total(3))
        assertEquals(14_000, latte.total(3, discount = 1_000))
        assertEquals(10_000, sum(listOf(latte, latte)))
    }

    // region members
    /** 이름 줄이기를 켜든 끄든, 멤버의 이름은 코틀린에서 쓴 것이 아니다 */
    @Test
    fun memberNamesAreNotAPromise() {
        val fields: Array<String> = js("Object.keys")(latte)
        assertEquals(2, fields.size)
        assertEquals(undefined, latte.asDynamic().price)
    }
    // endregion
}
