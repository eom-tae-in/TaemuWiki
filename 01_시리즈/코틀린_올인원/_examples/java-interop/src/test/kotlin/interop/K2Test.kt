package interop

import interop.k2.NewLabel
import interop.k2.OldLabel
import kotlin.test.Test
import kotlin.test.assertEquals

class K2Test {
    @Test fun propertyOfTheSubclassWins() {
        val label = NewLabel()
        assertEquals("코틀린 프로퍼티", label.text)
        assertEquals("자바 필드", (label as OldLabel).text)
    }
}
