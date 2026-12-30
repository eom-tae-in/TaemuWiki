package libs

import kotlinx.html.a
import kotlinx.html.p
import kotlinx.html.stream.createHTML
import kotlinx.html.ul
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MenuPageTest {
    @Test
    fun tagsInTextBecomeText() =
        assertEquals("<p>&lt;b&gt;님, 어서 오세요</p>", greeting("<b>"))

    @Test
    fun writesTheWholePage() {
        val page = menuPage(listOf(MenuItem("라떼", 5000), MenuItem("식혜", 4000, soldOut = true)))
        assertEquals(
            """
            <!DOCTYPE html>
            <html>
              <head>
                <title>오늘의 메뉴</title>
              </head>
              <body>
                <h1>오늘의 메뉴</h1>
                <ul>
                  <li>라떼 5000원</li>
                  <li class="sold-out">식혜 4000원</li>
                </ul>
              </body>
            </html>
            """.trimIndent(),
            page.trimEnd(),
        )
    }

    @Test
    fun attributeAfterTextIsTooLate() {
        assertFailsWith<IllegalStateException> { lateAttribute() }
    }

    @Test
    fun unsafeKeepsTheTags() =
        assertEquals("<div><script>훔치기()</script></div>", rawText("<script>훔치기()</script>"))

    @Test
    fun addressIsNotChecked() =
        assertEquals("""<a href="javascript:훔치기()">홈페이지</a>""", homepageLink("javascript:훔치기()"))

    @Test
    fun libraryAllowsSomeWrongNesting() {
        assertEquals("<ul><p>문단</p></ul>", createHTML(prettyPrint = false).ul { p { +"문단" } })
        assertEquals("<a><a>속</a></a>", createHTML(prettyPrint = false).a { a { +"속" } })
    }
}
