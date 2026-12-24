package ser

import kotlin.test.Test
import kotlin.test.assertEquals

class ShopConfigTest {
    @Test
    fun readsComments() {
        // region hocon
        val text = """
            name = 모퉁이 카페   # 따옴표가 없어도 돼요
            open = true
        """
        assertEquals(ShopConfig("모퉁이 카페", port = 8080, open = true), shopConfigOf(text))
        // endregion
    }
}
