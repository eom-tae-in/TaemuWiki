package cafe

import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.TestInstance
import kotlin.test.Test
import kotlin.test.assertEquals

// region nested
class CartTest {
    private val cart = Cart()

    @Test
    fun `처음에는 비어 있다`() = assertEquals(0, cart.size)

    @Nested
    inner class `라떼를 담으면` {
        @BeforeEach
        fun addLatte() = cart.add("라떼")

        @Test
        fun `하나가 된다`() = assertEquals(1, cart.size)

        @Test
        fun `첫 메뉴가 라떼다`() = assertEquals("라떼", cart.first())
    }
}
// endregion

// region per-class
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SharedServerTest {
    private var started = 0

    @BeforeAll
    fun startOnce() {
        started++
    }

    @Test
    fun first() = assertEquals(1, started)

    @Test
    fun second() = assertEquals(1, started)
}
// endregion
