package core.compiler

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingSpecTest {
    @Test fun rightSideOfInGoesFirst() = assertEquals(listOf("오른쪽", "왼쪽"), orderOfIn())

    @Test fun safeCallEqualsItsExpansion() {
        for (text in listOf("모카", "", null)) assertEquals(lengthBySpec(text), lengthOf(text))
    }
}
