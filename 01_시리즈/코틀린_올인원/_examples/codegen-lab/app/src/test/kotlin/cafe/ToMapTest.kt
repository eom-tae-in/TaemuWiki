package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class ToMapTest {
    // region test
    @Test
    fun generatedFunctionReadsEveryValue() =
        assertEquals(mapOf("name" to "라떼", "price" to 4500, "memo" to null), Coffee("라떼", memo = null).toMap())
    // endregion

    @Test
    fun laterRoundSeesGeneratedType() =
        assertEquals(mapOf("label" to "A", "type" to MappedType.Coffee), Shelf("A", MappedType.Coffee).toMap())

    @Test
    fun usedLikeAnyFunction() = assertEquals("name=라떼, price=4500, memo=연하게", receipt(Coffee("라떼", memo = "연하게")))
}
