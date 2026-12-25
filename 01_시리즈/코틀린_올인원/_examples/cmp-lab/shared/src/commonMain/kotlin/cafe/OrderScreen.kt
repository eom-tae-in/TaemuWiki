// 노트: 60-02.
package cafe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// region screen
@Composable
fun OrderScreen(menus: List<String>, share: (String) -> Unit) {
    Column {
        BasicText("주문 공유하기", Modifier.clickable { share("라떼 2잔") })
        MenuBoard(menus)
    }
}
// endregion

// region board
@Composable
fun MenuBoard(menus: List<String>) = BoxWithConstraints {
    val columns = if (maxWidth < 600.dp) 1 else 3

    LazyVerticalGrid(GridCells.Fixed(columns)) {
        items(menus) { menu -> BasicText(menu) }
    }
}
// endregion
