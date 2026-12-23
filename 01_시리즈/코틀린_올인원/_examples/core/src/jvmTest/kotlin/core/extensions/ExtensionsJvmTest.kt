package core.extensions

import kotlin.test.Test
import kotlin.test.assertEquals

class ExtensionsJvmTest {
    @Test
    fun extensionIsAStaticMethodWithTheReceiverFirst() {
        val method = Class.forName("core.extensions.ExtensionFunctionsKt").getMethod("initials", String::class.java)
        assertEquals("다하", method.invoke(null, "다온 하람"))
        assertEquals(emptyList(), String::class.java.methods.filter { it.name == "initials" })
    }

    @Test
    fun contextParameterIsAnOrdinaryFirstParameter() {
        val method = Class.forName("core.extensions.ContextParametersKt")
            .getMethod("save", Logger::class.java, String::class.java)
        val logger = MemoryLogger()
        method.invoke(null, logger, "라테")
        assertEquals(listOf("저장 라테"), logger.lines)
    }
}
