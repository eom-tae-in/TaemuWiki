package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.test.Test
import kotlin.test.assertEquals

// 노트: 59-10. ran은 실행 횟수를 세려고만 둔다.
class PerformanceTest {
    private val ran = mutableListOf<String>()

    private fun counts(): Map<String, Int> = ran.groupingBy { it }.eachCount()

    // region screens
    @Composable
    fun EagerScreen(scroll: MutableIntState) {
        ran += "화면"
        Title(scroll.intValue)
    }

    @Composable
    fun LazyScreen(scroll: MutableIntState) {
        ran += "화면"
        LazyTitle { scroll.intValue }
    }

    @Composable
    fun Title(offset: Int) { ran += "제목"; Text("제목 -$offset") }

    @Composable
    fun LazyTitle(offset: () -> Int) { ran += "제목"; Text("제목 -${offset()}") }
    // endregion

    // region scroll
    private fun afterScrolling(content: @Composable (MutableIntState) -> Unit): Map<String, Int> {
        ran.clear()
        paperTest { screen ->
            val scroll = mutableIntStateOf(0)
            screen.show { content(scroll) }
            repeat(100) { scroll.intValue++; screen.frame() }
        }
        return counts()
    }
    // endregion

    // region deferred
    @Test
    fun readingLateRunsLess() {
        val eager = afterScrolling { EagerScreen(it) }
        assertEquals(mapOf("화면" to 101, "제목" to 101), eager)

        val lazy = afterScrolling { LazyScreen(it) }
        assertEquals(mapOf("화면" to 1, "제목" to 101), lazy)
    }
    // endregion

    // region buttons
    @Composable
    fun EveryStep(scroll: MutableIntState) {
        ran += "버튼"
        if (scroll.intValue > 30) Text("맨 위로")
    }

    @Composable
    fun OnlyWhenItFlips(scroll: MutableIntState) {
        ran += "버튼"
        val showButton by remember { derivedStateOf { scroll.intValue > 30 } }
        if (showButton) Text("맨 위로")
    }

    @Composable
    fun WithoutCache(scroll: MutableIntState) {
        ran += "버튼"
        val showButton by remember { computedStateOf { scroll.intValue > 30 } }
        if (showButton) Text("맨 위로")
    }
    // endregion

    // region flips
    @Test
    fun onlyWhenTheAnswerChanges() {
        assertEquals(mapOf("버튼" to 101), afterScrolling { EveryStep(it) })
        assertEquals(mapOf("버튼" to 2), afterScrolling { OnlyWhenItFlips(it) })
        assertEquals(mapOf("버튼" to 2), afterScrolling { WithoutCache(it) })
    }
    // endregion

    // region sort
    private fun sorted(menus: List<String>): List<String> {
        ran += "정렬"
        return menus.sorted()
    }

    @Composable
    fun SortsEveryTime(menus: List<String>, cups: Int) = Column {
        Text("${cups}잔")
        sorted(menus).forEach { Text(it) }
    }

    @Composable
    fun SortsOnce(menus: List<String>, cups: Int) = Column {
        Text("${cups}잔")
        remember(menus) { sorted(menus) }.forEach { Text(it) }
    }
    // endregion

    // region sort-test
    private fun sortsAfterTenCups(content: @Composable (Int) -> Unit): Int {
        ran.clear()
        paperTest { screen ->
            var cups by mutableStateOf(0)
            screen.show { content(cups) }
            repeat(10) { cups++; screen.frame() }
        }
        return ran.size
    }

    @Test
    fun rememberTheExpensivePart() {
        val menus = listOf("모카", "라테", "차")
        assertEquals(11, sortsAfterTenCups { SortsEveryTime(menus, it) })
        assertEquals(1, sortsAfterTenCups { SortsOnce(menus, it) })
    }
    // endregion

    // region backwards
    @Composable
    fun CountsItself() {
        ran += "본문"
        var opened by remember { mutableIntStateOf(0) }
        Button("열기") { opened++ }
        Text("${opened}번 열림")
        opened++   // 읽은 뒤에 고친다
    }

    @Test
    fun writingAfterReadingNeverSettles() = paperTest { screen ->
        screen.show { CountsItself() }
        screen.click("열기")
        ran.clear()
        repeat(10) { screen.frame() }   // 아무도 만지지 않는다
        assertEquals(10, ran.size)
    }
    // endregion

    @Composable
    fun Row(menu: String) { ran += menu; Text(menu) }

    private fun runAfterAdding(list: @Composable (List<String>) -> Unit): Int {
        paperTest { screen ->
            var menus by mutableStateOf((1..50).map { "메뉴 $it" })
            screen.show { list(menus) }
            ran.clear()
            menus = listOf("새 메뉴") + menus
            screen.frame()
        }
        return ran.size
    }

    // region add-top
    @Composable
    fun ByPlace(menus: List<String>) = Column {
        menus.forEach { Row(it) }
    }

    @Composable
    fun ByKey(menus: List<String>) = Column {
        menus.forEach { key(it) { Row(it) } }
    }

    @Test
    fun aKeySavesTheRest() {
        assertEquals(51, runAfterAdding { ByPlace(it) })
        assertEquals(1, runAfterAdding { ByKey(it) })
    }
    // endregion
}
