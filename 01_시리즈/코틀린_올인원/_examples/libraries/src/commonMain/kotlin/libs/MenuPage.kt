package libs

import kotlinx.html.FlowContent
import kotlinx.html.UL
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.head
import kotlinx.html.html
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.stream.appendHTML
import kotlinx.html.stream.createHTML
import kotlinx.html.title
import kotlinx.html.ul
import kotlinx.html.unsafe

data class MenuItem(val name: String, val price: Int, val soldOut: Boolean = false)

// region first
fun greeting(name: String): String =
    createHTML(prettyPrint = false).p { +"${name}님, 어서 오세요" }
// endregion

// region parts
fun UL.menuLine(item: MenuItem) = li {
    if (item.soldOut) classes = setOf("sold-out")
    +"${item.name} ${item.price}원"
}

fun FlowContent.menuList(items: List<MenuItem>) = ul {
    items.forEach { menuLine(it) }
}
// endregion

// region page
fun menuPage(items: List<MenuItem>): String = buildString {
    append("<!DOCTYPE html>\n")
    appendHTML().html {
        head { title("오늘의 메뉴") }
        body {
            h1 { +"오늘의 메뉴" }
            menuList(items)
        }
    }
}
// endregion

// region late-attribute
fun lateAttribute(): String = createHTML(prettyPrint = false).p {
    +"먼저 쓴 글"
    classes = setOf("late")
}
// endregion

// region unsafe
fun rawText(review: String): String =
    createHTML(prettyPrint = false).div { unsafe { +review } }
// endregion

// region link
fun homepageLink(address: String): String =
    createHTML(prettyPrint = false).a(href = address) { +"홈페이지" }
// endregion
