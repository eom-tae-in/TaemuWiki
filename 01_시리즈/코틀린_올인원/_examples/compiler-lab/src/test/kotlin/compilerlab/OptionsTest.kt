package compilerlab

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OptionsTest {
    private val source = """
        @Deprecated("newFee를 쓰세요")
        fun oldFee() = 1_000

        fun receipt(name: String): String {
            val label = name ?: "손님"
            var total = oldFee()
            return "${'$'}label ${'$'}total"
        }
    """.trimIndent()
    private val elvis = "Main.kt:5:22: warning: elvis operator (?:) always returns the left operand of non-nullable type 'String'."
    private val deprecated = "Main.kt:6:17: warning: 'fun oldFee(): Int' is deprecated. newFee를 쓰세요."

    @Test fun warningsDoNotStopTheBuild() {
        val compiled = compileText(source)
        assertTrue(compiled.succeeded)
        assertEquals(listOf(elvis, deprecated), compiled.messages)
    }

    @Test fun werrorStopsTheBuildButKeepsTheMessages() {
        val compiled = compileText(source, "-Werror")
        assertFalse(compiled.succeeded)
        assertEquals(listOf("error: warnings found and -Werror specified", elvis, deprecated), compiled.messages)
    }

    @Test fun oneWarningCanBecomeAnError() {
        val compiled = compileText(source, "-Xwarning-level=DEPRECATION:error")
        assertFalse(compiled.succeeded)
        assertContains(compiled.messages, deprecated.replace("warning", "error"))
    }

    @Test fun oneWarningCanBeTurnedOff() =
        assertEquals(listOf(deprecated), compileText(source, "-Xwarning-level=USELESS_ELVIS:disabled").messages)

    @Test fun werrorCanExcludeOneWarning() {
        val onlyDeprecation = source.replace("name ?: \"손님\"", "name")
        assertTrue(compileText(onlyDeprecation, "-Werror", "-Xwarning-level=DEPRECATION:warning").succeeded)
        assertFalse(compileText(onlyDeprecation, "-Werror").succeeded)
    }

    @Test fun extraWarningsNeedAnOption() {
        val names = compileText(source, "-Wextra", "-Xrender-internal-diagnostic-names").messages
            .map { it.substringAfter('[').substringBefore(']') }
        assertEquals(listOf("USELESS_ELVIS", "CAN_BE_VAL", "DEPRECATION"), names)
    }

    @Test fun errorsCannotBeLowered() = assertContains(
        compileText("fun size(text: String?) = text.length", "-Xwarning-level=UNSAFE_CALL:warning").messages.first(),
        "Changing the severity of errors is prohibited",
    )

    @Test fun onlyRecentLanguageVersionsAreSupported() {
        val results = listOf("2.5", "2.3", "2.2", "2.1", "1.9").associateWith { compileText("val x = 1", "-language-version", it) }
        assertEquals(listOf("2.5", "2.3", "2.2"), results.filterValues { it.succeeded }.keys.toList())
        assertContains(results.getValue("2.2").messages.single(), "language version 2.2 is deprecated")
        assertContains(results.getValue("1.9").messages.single(), "language version 1.9 is no longer supported")
    }
}
