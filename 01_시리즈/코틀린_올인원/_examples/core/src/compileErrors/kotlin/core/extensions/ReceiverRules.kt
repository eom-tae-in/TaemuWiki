// 노트: 16-03_수신_객체와_this_해석, 16-05_수신_객체_지정_람다
package core.extensions.errors

// region this-rules
class Shop(private val currency: String) {
    fun Int.priced(): String = "$this$currency"
}

val tag = 4500.priced() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)

fun outside(): String = this.toString() // ❌ 컴파일 오류(NO_THIS)
// endregion

// region dsl-rules
@DslMarker
annotation class PageDsl

@PageDsl
class Page {
    fun row(block: Row.() -> Unit) = Row().block()
}

@PageDsl
class Row {
    fun cell(text: String) = println(text)
}

fun page(block: Page.() -> Unit) = Page().block()

fun example() = page {
    row {
        cell("하나")
        row { } // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
// endregion
