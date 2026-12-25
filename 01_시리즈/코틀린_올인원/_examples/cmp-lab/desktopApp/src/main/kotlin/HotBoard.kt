// 노트: 60-08.
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.singleWindowApplication

fun main() = singleWindowApplication(title = "갈아 끼우기") { Board() }

// region board
val shop = "한 잔 더"

@Composable
fun Board() {
    var cups by remember {
        println("상태를 만듦")
        mutableStateOf(0)
    }
    LaunchedEffect(Unit) { cups += 3 }
    Label(cups)
}

@Composable
fun Label(cups: Int) {
    val line = "$shop: ${cups}잔 남음"
    SideEffect { println(line) }
}
// endregion
