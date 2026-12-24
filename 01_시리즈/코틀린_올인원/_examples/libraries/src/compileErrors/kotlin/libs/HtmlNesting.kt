package libs

import kotlinx.html.a
import kotlinx.html.div
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.stream.createHTML
import kotlinx.html.ul

// region nesting
val inside = createHTML().ul {
    li {
        li { +"항목 속 항목" } // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
val wrongAttribute = createHTML().div {
    href = "https://kotlinlang.org" // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion

// region allowed
val notHtml = createHTML(prettyPrint = false).ul { p { +"항목이 아닌 문단" } }
val linkInLink = createHTML(prettyPrint = false).a { a { +"링크 속 링크" } }
// endregion
