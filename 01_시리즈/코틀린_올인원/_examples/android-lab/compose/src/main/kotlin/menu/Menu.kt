package menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import paper.Text
import phone.Coupon

// 노트: 59-09. 컴파일러 보고서에서 무엇이 안정하다고 나오는지 본다.
// region classes
data class Menu(val name: String, val price: Int)

data class Draft(var name: String)

class Cart { var cups by mutableStateOf(0) }

data class Board(val title: String, val menus: List<Menu>)

@Immutable
data class PromisedBoard(val title: String, val menus: List<Menu>)

data class Ticket(val menu: Menu, val coupon: Coupon)
// endregion

// region one
@Composable
fun MenuLine(name: String) {
    Text(name)
}
// endregion

@Composable
fun MenuRow(menu: Menu) = Text(menu.name)

@Composable
fun MenuList(menus: List<Menu>) = Text("메뉴 ${menus.size}개")

@Composable
fun CouponRow(coupon: Coupon) = Text(coupon.name)
