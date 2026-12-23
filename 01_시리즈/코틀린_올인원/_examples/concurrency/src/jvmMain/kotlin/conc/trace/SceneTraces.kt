// 코루틴 장면들의 실행 기록 — 예제를 그대로 실행하면서 로그가 찍힌 줄, 스레드, 가상 시각, Job 상태를 적는다.
// 예제 코드는 관찰당하는 것을 모른다. 로그 목록(MutableList)만 바꿔 끼운다.
package conc.trace

import conc.cancel.ignoring
import conc.cancel.morningApart
import conc.cancel.morningTogether
import conc.cancel.openMorning
import conc.cancel.yielding
import conc.channels.bakery
import conc.channels.busyDay
import conc.channels.firstAnswer
import conc.context.cancelSoupOnly
import conc.context.shrinkOffScreen
import conc.context.shrinkOnScreen
import conc.coroutines.planTrip
import conc.coroutines.planTripSoldOut
import conc.coroutines.tripReport
import conc.coroutines.twoBlocking
import conc.coroutines.twoSuspending
import conc.flow.buffered
import conc.flow.conflated
import conc.flow.latestOnly
import conc.flow.leaveScreen
import conc.flow.plain
import conc.flow.readOnce
import conc.flow.readTwice
import conc.flow.takeTwo
import conc.hot.chat
import conc.hot.playFile
import conc.hot.playRadio
import conc.hot.watchScore
import conc.hot.watchSlowly
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler

private const val SOURCES = "_examples/concurrency/src"

/** 더해지는 순간 "무슨 말 · 몇 번째 줄 · 어느 스레드"를 함께 적는 로그. clock이 있으면 가상 시각도 적는다. */
private class LineLog(private val sourceFile: String, private val clock: (() -> Long)? = null) : ArrayList<String>() {
    val events = mutableListOf<Map<String, Any?>>()

    override fun add(element: String): Boolean {
        // 라이브러리의 inline 함수(CoroutineExceptionHandler)에 넘긴 람다는 우리 파일 이름이 남지 않는다. 그때는 0
        val line = Throwable().stackTrace.firstOrNull { it.fileName == sourceFile }?.lineNumber ?: 0
        events += linkedMapOf(
            "text" to element,
            "line" to line,
            "thread" to Thread.currentThread().name.substringBefore(" @"),
        ).also { event -> clock?.let { event["time"] = it() } }
        return super.add(element)
    }
}

private fun trace(scene: String, source: String, runs: Map<String, Any?>): Pair<String, String> {
    val content = linkedMapOf(
        "scene" to scene,
        "source" to source,
        "generator" to "$SOURCES/jvmMain/kotlin/conc/trace/SceneTraces.kt",
        "verified_with" to linkedMapOf(
            "kotlin" to KotlinVersion.CURRENT.toString(),
            "jvm" to System.getProperty("java.specification.version"),
        ),
        "runs" to runs,
    )
    return ".tools/viz/scenes/$scene/trace.json" to toJson(content) + "\n"
}

private fun lines(sourceFile: String, block: (MutableList<String>) -> Unit): List<Map<String, Any?>> =
    LineLog(sourceFile).also(block).events

/** 가상 시각 위에서 끝까지 실행하고, 로그마다 시각을 함께 적는다. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun timedLines(sourceFile: String, block: suspend (MutableList<String>) -> Unit): List<Map<String, Any?>> {
    val scheduler = TestCoroutineScheduler()
    val log = LineLog(sourceFile) { scheduler.currentTime }
    val job = CoroutineScope(StandardTestDispatcher(scheduler)).launch { block(log) }
    scheduler.advanceUntilIdle()
    check(job.isCompleted) { "$sourceFile: 끝나지 않았습니다" }
    return log.events
}

private fun blockingAndSuspending() = trace(
    "conc-blocking-vs-suspending", "$SOURCES/jvmMain/kotlin/conc/coroutines/BlockOrSuspend.kt",
    linkedMapOf(
        "blocking" to lines("BlockOrSuspend.kt") { twoBlocking(it) },
        "suspending" to lines("BlockOrSuspend.kt") { twoSuspending(it) },
    ),
)

/** 가상 시각을 조금씩 넘기며, 무언가 달라진 순간마다 로그와 Job 트리의 상태를 적는다. */
@OptIn(ExperimentalCoroutinesApi::class)
private class JobTreeWatcher(private val sourceFile: String, private val rootName: String) {
    private val scheduler = TestCoroutineScheduler()
    private val scope = CoroutineScope(StandardTestDispatcher(scheduler))
    private val log = LineLog(sourceFile)
    private val jobs = linkedMapOf<String, Job>()
    private val depths = mutableMapOf<String, Int>()
    private val finished = mutableListOf<String>()

    fun watch(stepMillis: Long, untilMillis: Long, block: suspend (MutableList<String>) -> Unit): List<Map<String, Any?>> {
        val driver = scope.launch { block(log) }
        val moments = mutableListOf<Map<String, Any?>>()
        while (scheduler.currentTime <= untilMillis) {
            val logged = log.events.size
            val done = finished.size
            driver.children.forEach { discover(it, rootName, 0) }
            scheduler.runCurrent()
            driver.children.forEach { discover(it, rootName, 0) }
            if (moments.isEmpty() || log.events.size > logged || finished.size > done) {
                moments += linkedMapOf(
                    "time" to scheduler.currentTime,
                    "log" to log.events.drop(logged),
                    "finished" to finished.drop(done),
                    "jobs" to jobs.map { (name, job) -> linkedMapOf("name" to name, "depth" to depths[name], "state" to stateOf(job)) },
                )
            }
            scheduler.advanceTimeBy(stepMillis)
        }
        check(driver.isCompleted) { "$sourceFile: ${untilMillis}ms 안에 끝나지 않았습니다" }
        return moments
    }

    private fun discover(job: Job, fallbackName: String, depth: Int) {
        val name = (job as? CoroutineScope)?.coroutineContext?.get(CoroutineName)?.name ?: fallbackName
        if (name !in jobs) {
            jobs[name] = job
            depths[name] = depth
            job.invokeOnCompletion { finished += name }
        }
        job.children.forEach { discover(it, "$name 안", depth + 1) }
    }

    /** Job의 toString()은 "이름{상태}@주소" 모양이다. 디버깅용 출력이라 학습용 관찰에만 쓴다. */
    private fun stateOf(job: Job): String = job.toString().substringAfter('{').substringBefore('}')
}

private fun dispatchers() = trace(
    "conc-dispatchers", "$SOURCES/jvmMain/kotlin/conc/context/Threads.kt",
    linkedMapOf(
        "on-screen" to lines("Threads.kt") { shrinkOnScreen(it) },
        "off-screen" to lines("Threads.kt") { shrinkOffScreen(it) },
    ),
)

private fun jobTree() = trace(
    "conc-job-tree", "$SOURCES/commonMain/kotlin/conc/coroutines/Structured.kt",
    linkedMapOf(
        "waits" to JobTreeWatcher("Structured.kt", "여행").watch(50, 400) { tripReport(it, ::planTrip) },
        "fails" to JobTreeWatcher("Structured.kt", "여행").watch(50, 400) { tripReport(it, ::planTripSoldOut) },
        "cancels-part" to JobTreeWatcher("JobTree.kt", "부른 곳").watch(50, 400) { cancelSoupOnly(it) },
    ),
)

private fun cooperativeCancellation() = trace(
    "conc-cooperative-cancellation", "$SOURCES/commonMain/kotlin/conc/cancel/Cooperative.kt",
    linkedMapOf(
        "ignoring" to lines("Cooperative.kt") { runBlocking { ignoring(it) } },
        "yielding" to lines("Cooperative.kt") { runBlocking { yielding(it) } },
    ),
)

private fun supervisor() = trace(
    "conc-supervisor", "$SOURCES/commonMain/kotlin/conc/cancel/Propagation.kt",
    linkedMapOf(
        "together" to JobTreeWatcher("Propagation.kt", "부른 곳").watch(50, 400) { openMorning(it, ::morningTogether) },
        "apart" to JobTreeWatcher("Propagation.kt", "부른 곳").watch(50, 400) { openMorning(it, ::morningApart) },
    ),
)

private fun coldFlow() = trace(
    "conc-cold-flow", "$SOURCES/commonMain/kotlin/conc/flow/FlowBasics.kt",
    linkedMapOf(
        "once" to timedLines("FlowBasics.kt") { readOnce(it) },
        "twice" to timedLines("FlowBasics.kt") { readTwice(it) },
    ),
)

private fun flowBuffering() = trace(
    "conc-flow-buffering", "$SOURCES/commonMain/kotlin/conc/flow/FlowBuffering.kt",
    linkedMapOf(
        "plain" to timedLines("FlowBuffering.kt") { plain(it) },
        "buffer" to timedLines("FlowBuffering.kt") { buffered(it) },
        "conflate" to timedLines("FlowBuffering.kt") { conflated(it) },
        "latest" to timedLines("FlowBuffering.kt") { latestOnly(it) },
    ),
)

private fun flowCancellation() = trace(
    "conc-flow-cancellation", "$SOURCES/commonMain/kotlin/conc/flow/FlowCancelling.kt",
    linkedMapOf(
        "take" to timedLines("FlowCancelling.kt") { takeTwo(it) },
        "leave" to timedLines("FlowCancelling.kt") { leaveScreen(it) },
    ),
)

private fun coldAndHot() = trace(
    "conc-cold-vs-hot", "$SOURCES/commonMain/kotlin/conc/hot/ColdAndHot.kt",
    linkedMapOf(
        "file" to timedLines("ColdAndHot.kt") { playFile(it) },
        "radio" to timedLines("ColdAndHot.kt") { playRadio(it) },
    ),
)

private fun hotSubscribers() = trace(
    "conc-state-shared-flow", "$SOURCES/commonMain/kotlin/conc/hot/Subscribers.kt",
    linkedMapOf(
        "state" to timedLines("Subscribers.kt") { watchScore(it) },
        "slow" to timedLines("Subscribers.kt") { watchSlowly(it) },
        "chat" to timedLines("Subscribers.kt") { chat(replay = 0, log = it) },
        "replay" to timedLines("Subscribers.kt") { chat(replay = 2, log = it) },
    ),
)

private fun channelCapacity() = trace(
    "conc-channel", "$SOURCES/commonMain/kotlin/conc/channels/Bakery.kt",
    linkedMapOf(
        "rendezvous" to timedLines("Bakery.kt") { bakery(Channel.RENDEZVOUS, it) },
        "one" to timedLines("Bakery.kt") { bakery(1, it) },
        "conflated" to timedLines("Bakery.kt") { bakery(Channel.CONFLATED, it) },
        "unlimited" to timedLines("Bakery.kt") { bakery(Channel.UNLIMITED, it) },
    ),
)

private fun selecting() = trace(
    "conc-select", "$SOURCES/commonMain/kotlin/conc/channels/Selecting.kt",
    linkedMapOf(
        "desk" to timedLines("Selecting.kt") { busyDay(it) },
        "answer" to timedLines("Selecting.kt") { firstAnswer(200, 120, it) },
        "timeout" to timedLines("Selecting.kt") { firstAnswer(500, 400, it) },
    ),
)

fun sceneTraces(): Map<String, String> = mapOf(
    blockingAndSuspending(), dispatchers(), jobTree(), cooperativeCancellation(), supervisor(),
    coldFlow(), flowBuffering(), flowCancellation(), coldAndHot(), hotSubscribers(),
    channelCapacity(), selecting(),
)
