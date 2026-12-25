// 노트: 60-08.
package cafe

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider

// region preview
@Preview(name = "휴대폰", widthDp = 360)
@Preview(name = "가게 컴퓨터", widthDp = 900)
@Composable
fun MenuBoardPreview() {
    MenuBoard(listOf("라떼", "모카", "말차"))
}
// endregion

// region samples
class MenuSamples : PreviewParameterProvider<List<String>> {
    override val values = sequenceOf(
        emptyList(),
        listOf("아주아주 긴 이름의 계절 한정 라떼"),
        List(30) { "메뉴 $it" },
    )
}

@Preview
@Composable
fun MenuBoardSamples(
    @PreviewParameter(MenuSamples::class) menus: List<String>,
) = MenuBoard(menus)
// endregion
