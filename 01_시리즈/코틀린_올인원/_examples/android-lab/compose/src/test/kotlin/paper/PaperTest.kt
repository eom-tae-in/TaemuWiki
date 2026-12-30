package paper

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
fun paperTest(block: suspend TestScope.(PaperScreen) -> Unit) = runTest {
    val screen = PaperScreen(this) { runCurrent() }
    try { block(screen) } finally { screen.close() }
}

class PaperTest {
    @Test
    fun counts() = paperTest { screen ->
        screen.show {
            var cups by remember { mutableStateOf(0) }
            Column {
                Text("라테 ${cups}잔")
                Button("한 잔 더") { cups++ }
                if (cups > 1) Text("많이 드시네요")
            }
        }
        println(screen.text().prependIndent("== "))
        screen.click("한 잔 더")
        screen.click("한 잔 더")
        println(screen.text().prependIndent("== "))
        assertEquals("라테 2잔\n[한 잔 더]\n많이 드시네요", screen.text())
    }
}
