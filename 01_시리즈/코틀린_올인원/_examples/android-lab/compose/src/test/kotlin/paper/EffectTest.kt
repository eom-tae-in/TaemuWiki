package paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy

// 노트: 59-08
@OptIn(ExperimentalCoroutinesApi::class)
class EffectTest {
    private val log = mutableListOf<String>()

    // region body
    @Composable
    fun Naive(cups: Int) {
        log += "화면 열림 기록"
        Text("${cups}잔")
    }

    @Composable
    fun Careful(cups: Int) {
        LaunchedEffect(Unit) { log += "화면 열림 기록" }
        Text("${cups}잔")
    }
    // endregion

    // region body-test
    private fun recordsAfterThreeCups(content: @Composable (Int) -> Unit): Int {
        log.clear()
        paperTest { screen ->
            var cups by mutableStateOf(0)
            screen.show { content(cups) }
            repeat(3) { cups++; screen.frame() }
        }
        return log.size
    }

    @Test
    fun theBodyRunsEveryTime() {
        assertEquals(4, recordsAfterThreeCups { Naive(it) })
        assertEquals(1, recordsAfterThreeCups { Careful(it) })
    }
    // endregion

    // region load
    private suspend fun load(menu: String): String {
        log += "$menu 묻기"
        try {
            delay(1000)
        } catch (e: CancellationException) {
            log += "$menu 취소"
            throw e
        }
        return "$menu 이야기"
    }

    @Composable
    fun Story(menu: String) {
        var story by remember { mutableStateOf("불러오는 중") }
        LaunchedEffect(menu) {
            story = "불러오는 중"
            story = load(menu)
        }
        Text(story)
    }
    // endregion

    // region restart
    @Test
    fun aNewKeyStartsOver() = paperTest { screen ->
        var menu by mutableStateOf("라테")
        screen.show { Story(menu) }
        advanceTimeBy(400)

        menu = "모카"
        screen.frame()
        advanceTimeBy(1001)
        screen.frame()

        assertEquals(listOf("라테 묻기", "라테 취소", "모카 묻기"), log)
        assertEquals("모카 이야기", screen.text())
    }
    // endregion

    // region leave
    @Test
    fun leavingCancels() = paperTest { screen ->
        var open by mutableStateOf(true)
        screen.show { if (open) Story("라테") }
        advanceTimeBy(400)

        open = false
        screen.frame()
        assertEquals(listOf("라테 묻기", "라테 취소"), log)
    }
    // endregion

    // region click-scope
    @Composable
    fun PayButton() {
        val scope = rememberCoroutineScope()
        var shown by remember { mutableStateOf("") }
        Button("결제") {
            scope.launch {
                shown = "보내는 중"
                delay(1000)
                shown = "끝"
            }
        }
        Text(shown)
    }
    // endregion

    @Test
    fun clicksUseTheirOwnScope() = paperTest { screen ->
        screen.show { PayButton() }
        screen.click("결제")
        screen.frame()
        assertEquals("[결제]\n보내는 중", screen.text())
        advanceTimeBy(1001)
        screen.frame()
        assertEquals("[결제]\n끝", screen.text())
    }

    // region listener
    class Bell {
        val listeners = mutableListOf<() -> Unit>()
        fun ring() = listeners.toList().forEach { it() }
    }

    @Composable
    fun Rings(bell: Bell) {
        var count by remember { mutableStateOf(0) }
        DisposableEffect(bell) {
            val listener = { count++; Unit }
            bell.listeners += listener
            onDispose { bell.listeners -= listener }
        }
        Text("벨 ${count}번")
    }
    // endregion

    // region dispose
    @Test
    fun whatWasHungIsTakenDown() = paperTest { screen ->
        val bell = Bell()
        var open by mutableStateOf(true)
        screen.show { if (open) Rings(bell) }
        repeat(2) { bell.ring() }
        screen.frame()
        assertEquals("벨 2번", screen.text())

        open = false
        screen.frame()
        assertEquals(0, bell.listeners.size)
    }
    // endregion

    // region stale
    @Composable
    fun Splash(onTimeout: () -> Unit) {
        LaunchedEffect(Unit) {
            delay(1000)
            onTimeout()
        }
    }

    @Composable
    fun FreshSplash(onTimeout: () -> Unit) {
        val latest by rememberUpdatedState(onTimeout)
        LaunchedEffect(Unit) {
            delay(1000)
            latest()
        }
    }
    // endregion

    /** 기다리는 동안 이름을 "손님"에서 "태무"로 바꿔요 */
    private fun nameCalled(content: @Composable (() -> Unit) -> Unit): String {
        log.clear()
        paperTest { screen ->
            var name by mutableStateOf("손님")
            screen.show {
                val current = name
                content { log += current }
            }
            name = "태무"
            screen.frame()
            advanceTimeBy(1001)
        }
        return log.single()
    }

    // region stale-test
    @Test
    fun theFirstLambdaIsRemembered() {
        assertEquals("손님", nameCalled { Splash(it) })
        assertEquals("태무", nameCalled { FreshSplash(it) })
    }
    // endregion

    // region sequence
    @Test
    fun effectsRunAfterTheScreenIsReady() = paperTest { screen ->
        screen.show {
            LaunchedEffect(Unit) { log += "LaunchedEffect" }
            DisposableEffect(Unit) { log += "DisposableEffect"; onDispose { } }
            SideEffect { log += "SideEffect" }
            Text("라테")
            log += "본문"
        }
        println("== " + log)
        assertEquals("본문", log.first())
    }
    // endregion

    // region side-key
    @Test
    fun aSideEffectCanHaveAKeyToo() = paperTest { screen ->
        var cups by mutableStateOf(0)
        var user by mutableStateOf("손님")
        screen.show {
            Text("$user ${cups}잔")
            val shownUser = user
            SideEffect(shownUser) { log += "기록기에 $shownUser" }
        }
        cups++
        screen.frame()
        user = "태무"
        screen.frame()
        assertEquals(listOf("기록기에 손님", "기록기에 태무"), log)
    }
    // endregion

    // region produce
    @Composable
    fun StoryInOneCall(menu: String) {
        val story by produceState("불러오는 중", menu) { value = load(menu) }
        Text(story)
    }
    // endregion

    @Test
    fun produceStateIsTheSameThing() = paperTest { screen ->
        screen.show { StoryInOneCall("라테") }
        assertEquals("불러오는 중", screen.text())
        advanceTimeBy(1001)
        screen.frame()
        assertEquals("라테 이야기", screen.text())
    }

    // region snapshot-flow
    @Test
    fun aStateCanBecomeAFlow() = paperTest { screen ->
        var scroll by mutableStateOf(0)
        screen.show {
            LaunchedEffect(Unit) {
                snapshotFlow { scroll > 3 }
                    .filter { it }
                    .collect { log += "세 줄 넘게 내림" }
            }
        }
        repeat(10) { scroll++; screen.frame() }
        assertEquals(listOf("세 줄 넘게 내림"), log)
    }
    // endregion
}
