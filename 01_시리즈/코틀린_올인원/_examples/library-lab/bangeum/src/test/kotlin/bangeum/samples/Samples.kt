package bangeum.samples

import bangeum.AgoFormat
import bangeum.AgoStyle
import bangeum.toAgoText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

// region sample
fun showAgo() {
    println(20.seconds.toAgoText())  // 방금 전
    println(5.8.hours.toAgoText())   // 5시간 전

    val badge = AgoFormat { style = AgoStyle.SHORT }
    println(3.minutes.toAgoText(badge)) // 3분
}
// endregion

class SamplesTest {
    // region sample-test
    @Test
    fun sampleCommentsAreTrue() {
        val printed = captureOutput(::showAgo)
        assertEquals(listOf("방금 전", "5시간 전", "3분"), printed.lines())
    }
    // endregion
}

private fun captureOutput(block: () -> Unit): String {
    val original = System.out
    val buffer = java.io.ByteArrayOutputStream()
    System.setOut(java.io.PrintStream(buffer, true, Charsets.UTF_8))
    try {
        block()
    } finally {
        System.setOut(original)
    }
    return buffer.toString(Charsets.UTF_8).trim()
}
