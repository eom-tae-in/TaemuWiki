package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class ToMapMemberTest {
    @Test
    fun memberSeesPrivateValuesToo() = assertEquals("name=라떼, cost=1200", receipt(Coffee("라떼", 1200)))
}
