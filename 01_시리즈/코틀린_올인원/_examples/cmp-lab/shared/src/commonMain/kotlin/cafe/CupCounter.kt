// 노트: 60-01, 60-02.
package cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// region card
@Composable
fun CupCounter(menu: String) {
    var cups by remember { mutableIntStateOf(1) }

    Column(Modifier.background(Color(0xFFFFF3E0)).padding(16.dp)) {
        BasicText("$menu ${cups}잔")
        BasicText("한 잔 더", Modifier.clickable { cups++ })
    }
}
// endregion
