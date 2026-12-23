package core.intro.env

import kotlin.test.Test
import kotlin.test.assertEquals

class ClassFileVersionJvmTest {
    @Test
    fun thisProjectTargetsJava21() {
        val resource = checkNotNull(javaClass.getResourceAsStream("/core/intro/env/ClassFileVersionKt.class"))
        val header = resource.use { it.readNBytes(8) }.map { it.toInt() and 0xFF }
        assertEquals(65, classFileMajor(header))
        assertEquals(21, requiredJava(classFileMajor(header)))
    }
}
