package bangeum

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class GuideTest {
    private val guide = File("start-here.md").readText()
    private val samples = File("src/test/kotlin/bangeum/samples/Samples.kt").readText()
    private val changes = File("changes.md").readLines()
    private val version = System.getProperty("library.version")
    private val codeBlock = Regex("```kotlin\n(.*?)```", RegexOption.DOT_MATCHES_ALL)

    // region examples
    @Test
    fun everyExampleIsARealSample() {
        val examples = codeBlock.findAll(guide)
            .map { it.groupValues[1].withoutIndent() }

        assertEquals(2, examples.count())
        examples.forEach { assertContains(samples.withoutIndent(), it) }
    }
    // endregion

    // region version
    @Test
    fun guideAndChangesNameThisVersion() {
        assertContains(guide, "bangeum:bangeum:$version\"")
        assertContains(changes.first { it.startsWith("## ") }, version)
    }
    // endregion
}

private fun String.withoutIndent(): String = lines().joinToString("\n") { it.trim() }.trim()
