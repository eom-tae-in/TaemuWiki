package cafe

import io.micrometer.context.ContextRegistry
import io.micrometer.context.integration.Slf4jThreadLocalAccessor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.slf4j.MDC
import org.springframework.core.PropagationContextElement

class PropagationTest {
    @Test
    fun springCarriesWhatMicrometerKnows(): Unit = runBlocking {
        ContextRegistry.getInstance().registerThreadLocalAccessor(Slf4jThreadLocalAccessor("trace"))
        MDC.put("trace", "a-1")
        try {
            withContext(Dispatchers.IO) { assertEquals(null, MDC.get("trace")) }
            withContext(Dispatchers.IO + PropagationContextElement()) {
                delay(5)
                assertEquals("a-1", MDC.get("trace"))
            }
        } finally {
            MDC.remove("trace")
        }
    }
}
