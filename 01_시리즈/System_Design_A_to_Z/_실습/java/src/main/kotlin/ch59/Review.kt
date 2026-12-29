package ch59

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import lab.Lab.*

/** 설계 결정문의 "다시 볼 조건"을 켜져 있는 시스템에 물어봐요. 쓰는 법: ReviewKt 앱주소 DB주소 제목 */
// #region decisions
class Decision(val title: String, val watch: String, val unit: String,
               val limit: Double, val ask: System.() -> Double)

val decisions = listOf(
    Decision("01 승인은 원본이", "300ms를 넘긴 대여 응답", "%", 1.0) { slow(0.3) },
    Decision("02 후속 일은 나중에", "가장 오래 안 준 보상", "초", 60.0) { sql(UNPAID) },
    Decision("03 한 DB에 함께", "대여 한 건의 크기 × 1년", "GB", 200.0) { sql(YEAR) },
    Decision("04 모르면 모름으로", "3초 넘게 확인 못 한 대여", "%", 1.0) { sql(LATE) },
    Decision("05 지역마다 따로", "B에서 3초 넘게 걸린 대여", "%", 1.0) { sql(LATE_B) },
    Decision("06 밖과 견주고 연다", "마지막 훈련의 복구 시간", "초", 1800.0) { drill() },
)
// #endregion

// #region asks
const val UNPAID = """
    SELECT coalesce(max(extract(epoch FROM now() - returned_at)), 0)
      FROM rides r WHERE state = 'RETURNED'
       AND NOT EXISTS (SELECT FROM grants g WHERE g.ride_id = r.id)"""

const val YEAR = """
    SELECT sum(pg_total_relation_size(t::regclass)) / (SELECT count(*) FROM rides)
           * 90000 * 365 / 1e9
      FROM unnest(ARRAY['rides', 'ride_intents', 'lock_commands', 'outbox', 'grants']) t"""

const val LATE = """
    SELECT 100.0 * count(*) FILTER (
             WHERE coalesce(confirmed_at, now()) - created_at > interval '3 seconds')
           / greatest(count(*), 1)
      FROM lock_commands WHERE created_at > now() - interval '15 seconds'"""
// #endregion

const val LATE_B = """
    SELECT 100.0 * count(*) FILTER (
             WHERE coalesce(confirmed_at, now()) - c.created_at > interval '3 seconds')
           / greatest(count(*), 1)
      FROM lock_commands c JOIN rides r ON r.id = c.ride_id
     WHERE r.tenant_id = 'B' AND c.created_at > now() - interval '15 seconds'"""

class System(private val home: String, private val db: Connection) {
    private val http = HttpClient.newHttpClient()
    fun sql(q: String) = (one<Any>(db, q) as Number).toDouble()
    /** Prometheus 지표의 칸에서, 정한 시간을 넘긴 요청의 몫을 구해요 */
    fun slow(seconds: Double, uri: String = "/v1/ride-intents"): Double {
        val lines = http.send(HttpRequest.newBuilder(URI("$home/actuator/prometheus")).build(), HttpResponse.BodyHandlers.ofString()).body().lines().filter { "uri=\"$uri\"" in it }.toList()
        val all = lines.filter { it.startsWith("http_server_requests_seconds_count") }.sumOf { it.substringAfterLast(' ').toDouble() }
        val quick = lines.filter { it.startsWith("http_server_requests_seconds_bucket") && "le=\"$seconds\"" in it }.sumOf { it.substringAfterLast(' ').toDouble() }
        return if (all == 0.0) 0.0 else 100 * (all - quick) / all
    }
    /** 58장의 복구 훈련 기록에서 마지막으로 다시 연 때를 읽어요 */
    fun drill() = Regex("""([\d.]+)초\s+다시 염""").find(Files.readString(Path.of("기록/scripts/58-restore.txt")))!!.groupValues[1].toDouble()
}

fun main(a: Array<String>) = DriverManager.getConnection(a[1]).use { db ->
    val s = System(a[0], db)
    say("[%s]", a[2])
    for (d in decisions) {
        val now = d.ask(s)
        say("  %s%s%s%s", pad(d.title, 22), pad(d.watch, 28), pad("%.1f%s / %.0f%s".format(now, d.unit, d.limit, d.unit), 20), if (now <= d.limit) "유지" else "다시 보기")
    }
}
