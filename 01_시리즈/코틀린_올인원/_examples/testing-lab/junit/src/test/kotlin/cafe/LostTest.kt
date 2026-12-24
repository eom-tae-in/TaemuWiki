package cafe

import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.testkit.engine.EngineTestKit
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

// region lost
class Lost {
    @Test
    fun neverRuns() = assertNotNull(Cart().first())
}
// endregion

class LostTest {
    @Test
    fun testWithReturnValueIsSkipped() {
        val kit = EngineTestKit.engine("junit-jupiter").selectors(selectClass(Lost::class.java))
        assertEquals(0, kit.execute().testEvents().started().count())
        assertContains(kit.discover().discoveryIssues.single().message(), "must not return a value")
    }
}
