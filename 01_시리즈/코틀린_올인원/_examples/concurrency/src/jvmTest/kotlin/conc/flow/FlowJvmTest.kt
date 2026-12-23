package conc.flow

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class FlowJvmTest {
    @Test
    fun transparencyIsCheckedOnJvm() = runTest {
        val failure = assertFailsWith<IllegalStateException> { stubborn().collect { error("화면이 깨짐") } }
        assertContains(failure.message.orEmpty(), "Flow exception transparency is violated")
    }
}
