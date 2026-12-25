// 노트: 60-05.
package cafe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// region expect
@Composable
expect fun HtmlNotice(html: String, modifier: Modifier = Modifier)
// endregion

// region board
@Composable
fun NoticeBoard() {
    var left by remember { mutableIntStateOf(3) }

    Column {
        BasicText("주문하기", Modifier.clickable { left-- })
        HtmlNotice(
            html = "<b>라떼</b> ${left}잔 남았어요",
            modifier = Modifier.size(240.dp, 60.dp),
        )
    }
}
// endregion
