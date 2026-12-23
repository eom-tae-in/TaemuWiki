// 17-01, 17-02 예제의 JVM 동작
package core.inlining

import kotlin.test.Test
import kotlin.test.assertEquals

class InliningJvmTest {
    @Test
    fun lambdaIdentity() {
        assertEquals(true to false, sameObjects())
    }

    @Test
    fun inlinedFunctionHasNoStackFrame() {
        val inlined = logged(mutableListOf(), "스택") { methodNames() }
        assertEquals(false, "logged" in inlined)
        var called = emptyList<String>()
        repeatCalling(1) { called = methodNames() }
        assertEquals(true, "repeatCalling" in called)
    }

    private fun methodNames(): List<String> = Throwable().stackTrace.map { it.methodName }
}
