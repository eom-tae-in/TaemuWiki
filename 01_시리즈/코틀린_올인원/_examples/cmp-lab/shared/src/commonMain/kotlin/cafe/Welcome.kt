// 노트: 60-03.
package cafe

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import cafe.res.Res
import cafe.res.cup
import cafe.res.cups
import cafe.res.greeting
import cafe.res.order_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// region screen
@Composable
fun Welcome(name: String, count: Int) = Column {
    Image(painterResource(Res.drawable.cup), contentDescription = null)
    BasicText(stringResource(Res.string.order_title))
    BasicText(stringResource(Res.string.greeting, name))
    BasicText(pluralStringResource(Res.plurals.cups, count, count))
}
// endregion

// region file
suspend fun loadMenu(): Map<String, Int> {
    val csv = Res.readBytes("files/menu.csv").decodeToString()

    return csv.trim().lines().associate { line ->
        val (name, price) = line.split(",")
        name to price.toInt()
    }
}
// endregion
