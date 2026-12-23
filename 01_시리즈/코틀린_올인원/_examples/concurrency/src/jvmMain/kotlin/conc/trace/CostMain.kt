// 시각화 V35(conc-cost-comparison)의 측정기 — 기다리는 일 N개를 만들어 모두 멈추게 하는 데 든 시간과 메모리.
// 측정값은 컴퓨터마다 다르므로 CI에서 비교하지 않는다. 다시 재려면 _examples/gradlew -p _examples :concurrency:measureCost
//
// 사용: CostMainKt --root <시리즈 폴더>   (전체 측정, 설정마다 새 JVM을 띄운다)
//       CostMainKt --one <방식> <개수>    (한 번 측정)
package conc.trace

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch

private val PLANS = listOf(
    "platform" to listOf(1_000, 4_000),
    "virtual" to listOf(1_000, 4_000, 10_000, 100_000),
    "coroutine" to listOf(1_000, 4_000, 10_000, 100_000),
)
private const val ROUNDS = 5

private fun residentKilobytes(): Long =
    ProcessBuilder("ps", "-o", "rss=", "-p", ProcessHandle.current().pid().toString())
        .start().inputReader().readText().trim().toLong()

// region measured
private fun startThreads(builder: Thread.Builder, count: Int, allWaiting: CountDownLatch, gate: CountDownLatch) =
    List(count) {
        builder.start {
            allWaiting.countDown()
            gate.await()
        }
    }

private fun startCoroutines(count: Int, allWaiting: CountDownLatch, gate: CompletableDeferred<Unit>) =
    Thread.ofPlatform().start {
        runBlocking(Dispatchers.Default) {
            repeat(count) {
                launch {
                    allWaiting.countDown()
                    gate.await()
                }
            }
        }
    }
// endregion

private fun holdAll(kind: String, count: Int, whileWaiting: () -> Unit) {
    val allWaiting = CountDownLatch(count)
    if (kind == "coroutine") {
        val gate = CompletableDeferred<Unit>()
        val runner = startCoroutines(count, allWaiting, gate)
        allWaiting.await()
        whileWaiting()
        gate.complete(Unit)
        runner.join()
    } else {
        val gate = CountDownLatch(1)
        val builder = if (kind == "platform") Thread.ofPlatform() else Thread.ofVirtual()
        val threads = startThreads(builder, count, allWaiting, gate)
        allWaiting.await()
        whileWaiting()
        gate.countDown()
        threads.forEach { it.join() }
    }
}

private fun measureOnce(kind: String, count: Int) {
    holdAll(kind, 50) {}
    System.gc()
    val memoryBefore = residentKilobytes()
    val start = System.nanoTime()
    var startedNanos = 0L
    var memoryWaiting = 0L
    holdAll(kind, count) {
        startedNanos = System.nanoTime() - start
        memoryWaiting = residentKilobytes()
    }
    println("$startedNanos ${memoryWaiting - memoryBefore}")
}

private fun runInNewJvm(kind: String, count: Int): Pair<Long, Long> {
    val java = File(System.getProperty("java.home"), "bin/java").path
    val process = ProcessBuilder(
        java, "-Xmx2g", "-XX:+UseSerialGC", "-cp", System.getProperty("java.class.path"),
        "conc.trace.CostMainKt", "--one", kind, "$count",
    ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    val (nanos, kilobytes) = process.inputReader().readText().trim().split(" ").map(String::toLong)
    check(process.waitFor() == 0)
    return nanos to kilobytes
}

private fun median(values: List<Long>): Long = values.sorted()[values.size / 2]

fun main(args: Array<String>) {
    if (args[0] == "--one") return measureOnce(args[1], args[2].toInt())
    val rows = PLANS.flatMap { (kind, counts) ->
        counts.map { count ->
            val rounds = List(ROUNDS) { runInNewJvm(kind, count) }
            linkedMapOf(
                "kind" to kind,
                "count" to count,
                "startMillis" to Math.round(median(rounds.map { it.first }) / 100_000.0) / 10.0,
                "memoryMegabytes" to Math.round(median(rounds.map { it.second }) / 102.4) / 10.0,
            ).also(::println)
        }
    }
    val report = linkedMapOf(
        "scene" to "conc-cost-comparison",
        "generator" to "_examples/concurrency/src/jvmMain/kotlin/conc/trace/CostMain.kt",
        "environment" to linkedMapOf(
            "date" to LocalDate.now().toString(),
            "os" to "${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")})",
            "processors" to Runtime.getRuntime().availableProcessors(),
            "jvm" to System.getProperty("java.runtime.version"),
            "kotlin" to KotlinVersion.CURRENT.toString(),
            "rounds" to ROUNDS,
        ),
        "rows" to rows,
    )
    File(args[args.indexOf("--root") + 1], ".tools/viz/scenes/conc-cost-comparison/measure.json").apply {
        parentFile.mkdirs()
        writeText(toJson(report) + "\n")
    }
}
