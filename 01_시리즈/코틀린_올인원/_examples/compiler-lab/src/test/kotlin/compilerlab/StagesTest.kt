package compilerlab

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class StagesTest {
    private val nameTag = Path.of("src/main/kotlin/compilerlab/stages/NameTag.kt")

    private val peeked: String by lazy {
        val original = System.out
        val printed = ByteArrayOutputStream()
        System.setOut(PrintStream(printed, true, Charsets.UTF_8))
        try {
            compile(listOf(nameTag), "-Xplugin=${System.getProperty("peek.jar")}")
        } finally {
            System.setOut(original)
        }
        printed.toString(Charsets.UTF_8)
    }

    @Test fun firKeepsSafeCallAndElvis() {
        val fir = peeked.substringBefore("== IR")
        assertContains(fir, """^nameOf R|<local>/guest|?.{ ${'$'}subj${'$'}.R|compilerlab/stages/Guest.name| } ?: String(손님)""")
        assertContains(fir, "nameOf(guest: R|compilerlab/stages/Guest?|): R|kotlin/String|")
    }

    @Test fun firAlreadyUnfoldsFor() {
        val fir = peeked.substringBefore("== IR")
        assertContains(fir, "while(")
        assertFalse("for(" in fir)
    }

    @Test fun irHasOnlyWhenAndTemporaries() {
        val ir = peeked.substringAfter("== IR")
        assertContains(ir, "val tmp0_safe_receiver: Guest? = guest")
        assertContains(ir, """EQEQ(arg0 = tmp1_elvis_lhs, arg1 = null) -> "손님"""")
        assertFalse("?:" in ir)
    }

    @Test fun loweringTurnsIteratorIntoCounter() {
        val before = dumpAround(nameTag, "ForLoopsLowering", "before")
        val after = dumpAround(nameTag, "ForLoopsLowering", "after")
        assertContains(before, "hasNext")
        assertFalse("hasNext" in after)
        assertContains(after, "inductionVariable")
    }
}
