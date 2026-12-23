// 노트: 21-02_타입_안전한_빌더, 21-03_@DslMarker로_수신_객체_제한, 21-05_암시적_수신_객체와_이름_해석(심화)
package core.dsl.errors

import core.dsl.Sheet
import core.dsl.html
import core.dsl.memo
import core.dsl.routes
import core.dsl.sheet

// region wrong-nesting
val broken = html {
    li { +"목록 밖의 항목" } // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    a { +"어디로?" } // ❌ 컴파일 오류(NO_VALUE_FOR_PARAMETER)
}
// endregion

// region outer-call
val mixed = sheet {
    section("준비물") {
        item("우산")
        line("도시락") // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
// endregion

// region extension-too
fun Sheet.divider() = line("----")

val divided = sheet {
    section("준비물") {
        divider() // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
    memo {
        append("늦지 않기")
        line("새 줄") // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
// endregion

// region no-fallback
fun line(text: String) = println(text)

val stuck = sheet {
    section("준비물") {
        line("도시락") // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
// endregion

// region handler
val nested = routes {
    get("/books") {
        get("/{id}") { "책" } // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
        "목록"
    }
}
// endregion
