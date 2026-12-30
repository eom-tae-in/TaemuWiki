package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class CoffeeMapsTest {
    @Test
    fun kaptGivesTheSameAnswer() = assertEquals("name=라떼, price=4500, memo=null", receipt(Coffee("라떼", memo = null)))
}
