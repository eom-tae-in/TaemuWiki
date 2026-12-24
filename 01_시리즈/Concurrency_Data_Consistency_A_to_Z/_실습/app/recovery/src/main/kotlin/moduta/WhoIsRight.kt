package moduta

import java.time.Duration
import java.time.Instant

/** 33장: 우리 기록과 장치가 다를 때 무엇을 할지 정하는 순수 함수. */
// #region judge
enum class Todo { NOTHING, WAIT, FINISH_RETURN, LOCK_CHECK, ASK_DEVICE }

data class Report(val open: Boolean, val at: Instant)     // 장치가 말한 것과 그때

/** held: 우리 기록으로 대여 중인가, changedAt: 우리 기록이 바뀐 때 */
fun judge(held: Boolean, changedAt: Instant, said: Report?, now: Instant): Todo =
    when {
        said == null || said.at < now - Duration.ofMinutes(5) -> Todo.ASK_DEVICE
        said.at < changedAt -> Todo.WAIT          // 우리 기록보다 옛날 이야기
        held == said.open -> Todo.NOTHING
        held -> Todo.FINISH_RETURN                // 잠겼는데 대여 중: 반납 확인
        else -> Todo.LOCK_CHECK                   // 열렸는데 대여 없음: 급해요
    }
// #endregion

fun main() {
    val now = Instant.parse("2026-05-18T01:00:00Z")
    fun ago(minutes: Long) = now - Duration.ofMinutes(minutes)
    val cases = listOf(
        listOf("대여 중, 장치 열림", true, ago(20), Report(true, ago(1)), Todo.NOTHING),
        listOf("대여 중, 장치 잠김", true, ago(20), Report(false, ago(1)), Todo.FINISH_RETURN),
        listOf("반납됨, 장치 열림", false, ago(20), Report(true, ago(1)), Todo.LOCK_CHECK),
        listOf("방금 대여, 그 전의 잠김 보고", true, ago(0), Report(false, ago(1)), Todo.WAIT),
        listOf("반납됨, 보고가 9분 전", false, ago(20), Report(true, ago(9)), Todo.ASK_DEVICE),
        listOf("대여 중, 보고 없음", true, ago(20), null, Todo.ASK_DEVICE),
    )
    for ((name, held, changed, said, want) in cases) {
        val got = judge(held as Boolean, changed as Instant, said as Report?, now)
        println("$name: $got"); check(got == want) { name.toString() }
    }
}
