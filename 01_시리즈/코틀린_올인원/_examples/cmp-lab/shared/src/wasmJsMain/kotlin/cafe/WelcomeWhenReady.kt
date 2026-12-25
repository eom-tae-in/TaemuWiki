// 노트: 60-06.
package cafe

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import cafe.res.Res
import cafe.res.cup
import org.jetbrains.compose.resources.preloadImageVector

// region preload
@Composable
fun WelcomeWhenReady(name: String) {
    val cup by preloadImageVector(Res.drawable.cup)

    if (cup == null) BasicText("여는 중") else Welcome(name, count = 1)
}
// endregion
