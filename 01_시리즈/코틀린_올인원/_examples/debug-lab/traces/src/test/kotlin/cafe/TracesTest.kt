package cafe

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TracesTest {
    private fun framesOf(block: () -> Unit): List<StackTraceElement> =
        runCatching(block).exceptionOrNull()!!.stackTrace.toList()

    @Test
    fun requireNotNullLeavesNoFrameOfItsOwn() {
        assertEquals("parsePrice", framesOf { parsePrice("오천") }.first().methodName)
    }

    @Test
    fun inlineLambdaBelongsToTheCaller() {
        assertEquals("viaLambda", framesOf { Menu.load().viaLambda() }[1].methodName)
    }

    @Test
    fun storedLambdaGetsItsOwnFrameAndTheCopiedLoopGetsAFakeLine() {
        val (lambda, caller) = framesOf { Menu.load().viaStored() }.drop(1)
        assertEquals("viaStored\$lambda$0", lambda.methodName)
        assertEquals("viaStored", caller.methodName)
        assertTrue(caller.lineNumber > LAST_LINE, "${caller.lineNumber}번 줄은 파일에 없는 줄이어야 해요")
    }

    @Test
    fun totalSubtractsTheReturnedCookie() {
        assertEquals(7000, total(listOf(Line("라떼", 4500, 2), Line("쿠키", 2000, -1))))
    }

    @Test
    fun copyableExceptionRemembersItsCaller() {
        assertFalse("importMenu" in framesOf { runBlocking { importMenu(BadRow(3)) } }.map { it.methodName })
        assertTrue("importMenu" in framesOf { runBlocking { importMenu(RecoverableBadRow(3)) } }.map { it.methodName })
    }

    private companion object {
        const val LAST_LINE = 44
    }
}
