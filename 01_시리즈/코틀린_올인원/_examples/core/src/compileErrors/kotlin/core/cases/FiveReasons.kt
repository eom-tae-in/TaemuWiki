// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 62-12_스마트_캐스트_불가_오류 §3
package core.cases.errors

import core.cases.OrderSlip
import core.cases.Table

class Menu(private val price: Int?) {
    val shown: Int? get() = price
    val once: Int? by lazy { price }
}

// region five-reasons
fun mutable(table: Table) = if (table.guest == null) 0
    else table.guest.length // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)

fun otherModule(slip: OrderSlip) = if (slip.memo == null) 0
    else slip.memo.length // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)

fun getter(menu: Menu) = if (menu.shown == null) 0
    else menu.shown + 500 // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)

fun delegated(menu: Menu) = if (menu.once == null) 0
    else menu.once + 500 // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)

fun captured(first: String?): Int {
    var guest: String? = first
    val leave = { guest = null }
    return if (guest == null) 0
    else guest.length // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)
}
// endregion
