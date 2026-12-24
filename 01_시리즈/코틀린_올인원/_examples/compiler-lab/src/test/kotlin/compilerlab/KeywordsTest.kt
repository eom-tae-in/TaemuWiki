// 노트: 99-04_코틀린_키워드
package compilerlab

import org.jetbrains.kotlin.com.intellij.psi.tree.TokenSet
import org.jetbrains.kotlin.lexer.KtTokens
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeywordsTest {
    // region lists
    private val hard = """
        as break class continue do else false for fun if in interface is null object
        package return super this throw true try typealias typeof val var when while
    """.words()
    private val soft = """
        by catch constructor context delegate dynamic field file finally get import
        init param property receiver set setparam value where
    """.words()
    private val modifiers = """
        abstract actual annotation companion const crossinline data enum expect external
        final infix inline inner internal lateinit noinline open operator out override
        private protected public reified sealed suspend tailrec vararg
    """.words()
    // endregion
    private val onlyInTheCompiler = "all contract error".words()

    private fun String.words(): Set<String> = trim().split(Regex("\\s+")).toSet()
    private fun TokenSet.words(): Set<String> = types.map { it.toString() }.toSet()
    private fun filesOf(words: Set<String>, code: (String) -> String): List<Path> {
        val folder = Files.createTempDirectory("keywords")
        return words.map { word -> folder.resolve("K_$word.kt").apply { writeText("package of_$word\n" + code(word)) } }
    }

    @Test fun compilerHasTheSameLists() {
        val hardInCompiler = KtTokens.KEYWORDS.words().filter { it == it.lowercase() }.toSet()
        assertEquals(hard, hardInCompiler)
        assertEquals(soft + modifiers + onlyInTheCompiler, KtTokens.SOFT_KEYWORDS.words())
    }

    // region hard
    @Test fun hardKeywordsCannotBeNames() {
        val compiled = compile(filesOf(hard) { word -> "val $word = 1" })
        val refused = compiled.messages
            .map { it.substringAfterLast("K_").substringBefore(".kt") }
        assertEquals(hard, refused.toSet())
    }

    @Test fun backticksMakeAnyWordAName() {
        val files = filesOf(hard) { word -> "val `$word` = 1" }
        assertTrue(compile(files).succeeded)
    }
    // endregion

    // region soft
    @Test fun otherKeywordsCanBeNames() {
        val compiled = compile(
            filesOf(soft + modifiers + onlyInTheCompiler) { word ->
                """
                class Box(val $word: Int)
                fun $word($word: Int): Int = $word + 1
                val answer = $word($word = 1) + Box($word = 2).$word
                """.trimIndent()
            },
        )
        assertEquals(emptyList(), compiled.messages)
    }
    // endregion

    // region places
    @Test fun oneWordInTwoPlaces() {
        fun works(code: String): Boolean =
            compile(filesOf(setOf("place")) { code }).succeeded
        assertTrue(works("data class Menu(val name: String)"))
        assertTrue(works("fun load() = 1\nval data = load()"))
        assertFalse(works("val object = 1"))
        assertTrue(works("val `object` = 1"))
    }
    // endregion
}
