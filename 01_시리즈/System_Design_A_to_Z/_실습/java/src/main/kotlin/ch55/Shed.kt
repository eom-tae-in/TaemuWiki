package ch55

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import lab.Lab.*
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/** 자리 여덟 개인 서버에 네 가지 일이 몰려요. 똑같이 대할 때와 중요한 순서로 줄일 때를 견줘요. 일은 정해진 시간만큼 자리를 차지하는 흉내예요. */
enum class Job(val title: String, val perSecond: Int, val ms: Long) {
    RETURN("반납 확인", 60, 20), PLACE("위치 저장", 900, 5), PHOTO("사진 변환", 30, 150), NEWS("행사 알림", 500, 10)
}

// #region plan
/** 몰렸을 때의 약속. seats는 쓸 수 있는 자리, keep은 몇 건에 하나를 받는지 */
data class Rule(val seats: Int, val keep: Int = 1, val wait: Long = 60_000)

val busy = mapOf(
    Job.RETURN to Rule(seats = 3),                 // 자리를 따로 떼어 둬요
    Job.PLACE to Rule(seats = 3, keep = 3, wait = 200),    // 5초마다 → 15초마다
    Job.PHOTO to Rule(seats = 1),                  // 늦어도 돼요. 줄에 둬요
    Job.NEWS to Rule(seats = 1),                   // 가장 나중. 줄에 둬요
)
// #endregion
val calm = Job.entries.associateWith { Rule(seats = 8) }

class Seen { val took = ConcurrentLinkedQueue<Double>(); val skipped = AtomicInteger(); val waiting = AtomicInteger() }

suspend fun play(title: String, rules: Map<Job, Rule>, shared: Boolean) = coroutineScope {
    val one = Semaphore(8); val gates = Job.entries.associateWith { if (shared) one else Semaphore(rules.getValue(it).seats) }
    val seen = Job.entries.associateWith { Seen() }; val crowd = CoroutineScope(Dispatchers.Default + SupervisorJob()); val start = System.nanoTime()
    Job.entries.map { job -> launch(Dispatchers.Default) {
        val rule = rules.getValue(job); val gate = gates.getValue(job); val my = seen.getValue(job)
        repeat(job.perSecond * 5) { i ->
            val due = start + i * 1_000_000_000L / job.perSecond; delay(((due - System.nanoTime()) / 1_000_000).coerceAtLeast(0))
            if (i % rule.keep != 0) { my.skipped.incrementAndGet(); return@repeat }
            crowd.launch {
                val came = System.nanoTime(); my.waiting.incrementAndGet()
                // #region gate
                val inside = withTimeoutOrNull(rule.wait) { gate.acquire(); true }
                if (inside == null) {                      // 기다릴 만큼 기다렸어요
                    my.skipped.incrementAndGet(); my.waiting.decrementAndGet()
                    return@launch
                }
                try { delay(job.ms) } finally { gate.release() }
                // #endregion
                my.waiting.decrementAndGet(); my.took.add((System.nanoTime() - came) / 1e6)
            }
        }
    } }.joinAll()
    say("%s", title)
    for (job in Job.entries) {
        val my = seen.getValue(job); val done = ArrayList(my.took); val p95 = if (done.isEmpty()) "없음" else "%,.0fms".format(percentile(done, 95.0))
        say("  %s%s%s%s%,d건", pad(job.title, 12), pad("%,d건".format(done.size), 10), pad(p95, 10), pad("%,d건".format(my.skipped.get()), 10), my.waiting.get())
    }
    crowd.cancel()
}

fun main() = runBlocking {
    say("[다섯 초 동안 필요한 자리 %.1f개, 있는 자리 8개]", Job.entries.sumOf { it.perSecond * it.ms } / 1000.0)
    say("  %s%s%s%s%s", pad("일", 12), pad("끝냄", 10), pad("p95", 10), pad("안 받음", 10), "줄에 남음")
    play("모두 똑같이", calm, shared = true)
    play("중요한 순서로", busy, shared = false)
}
