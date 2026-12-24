package ch30

import lab.Lab.*
import lab.Pg
import org.apache.kafka.clients.admin.AlterConfigOp
import org.apache.kafka.clients.admin.ConfigEntry
import org.apache.kafka.common.config.ConfigResource
import org.springframework.beans.factory.annotation.Value
import org.springframework.beans.factory.getBean
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

/** 커밋 뒤에 보내는 방법(AFTER_COMMIT)과 보낼 편지함을 같은 고장으로 견줘요. */
data class Returned(val ride: String)

// #region after
open class ReturnAndNotify(
    private val jdbc: JdbcTemplate,
    private val events: ApplicationEventPublisher,
) : ReturnRides {
    @Transactional
    override fun giveBack(ride: String, trouble: () -> Unit) {
        jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?", ride)
        events.publishEvent(Returned(ride))
        trouble()
    }
}

open class SendAfterCommit(
    private val kafka: KafkaTemplate<String, String>,
    @param:Value("\${topic}") private val topic: String,
) {
    @TransactionalEventListener(phase = AFTER_COMMIT)      // DB 커밋이 끝난 뒤에만 불려요
    open fun on(e: Returned) {
        kafka.send(topic, "A:${e.ride}", "E-${e.ride},200").get()
    }
}
// #endregion

// #region outbox
open class ReturnWithOutbox(
    private val jdbc: JdbcTemplate,
    @param:Value("\${topic}") private val topic: String,
) : ReturnRides {
    @Transactional
    override fun giveBack(ride: String, trouble: () -> Unit) {
        jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?", ride)
        jdbc.update(
            """INSERT INTO outbox(event_id, topic, record_key, body)
               VALUES (?, ?, ?, ?)""",
            "E-$ride", topic, "A:$ride", "E-$ride,200",
        )
        trouble()
    }
}

open class Relay(
    private val jdbc: JdbcTemplate,
    private val kafka: KafkaTemplate<String, String>,
) {
    @Scheduled(fixedDelay = 200)
    @Transactional                                         // 고른 줄을 잡고 있는 동안만
    open fun carry() {
        val letters = jdbc.queryForList(
            """SELECT seq, topic, record_key, body FROM outbox
               WHERE sent_at IS NULL ORDER BY seq LIMIT 100
               FOR UPDATE SKIP LOCKED""",
        )
        for (l in letters) {
            fun text(name: String) = l[name] as String
            kafka.send(text("topic"), text("record_key"), text("body")).get()
            jdbc.update(
                "UPDATE outbox SET sent_at = now() WHERE seq = ?", l["seq"])
        }
    }
}
// #endregion

interface ReturnRides { fun giveBack(ride: String, trouble: () -> Unit = {}) }

@EnableAutoConfiguration
@Import(ReturnAndNotify::class, SendAfterCommit::class)
open class AfterCommitApp

@EnableAutoConfiguration
@EnableScheduling
@Import(ReturnWithOutbox::class, Relay::class)
open class OutboxApp

fun app(way: String, schema: String, topic: String) =
    SpringApplicationBuilder(if (way == "after") AfterCommitApp::class.java else OutboxApp::class.java)
        .properties("logging.level.root=off")
        .run("--topic=$topic", "--spring.datasource.url=${Pg.URL}&currentSchema=$schema")

/** 브로커가 이 토픽으로 오는 것을 거절하거나 다시 받게 해요. */
fun refuse(topic: String, on: Boolean) {
    val op = AlterConfigOp(ConfigEntry("max.message.bytes", if (on) "1" else "1000000"), AlterConfigOp.OpType.SET)
    admin().use { it.incrementalAlterConfigs(mapOf(ConfigResource(ConfigResource.Type.TOPIC, topic) to listOf(op))).all().get() }
    Thread.sleep(300)
}

fun main(args: Array<String>) {
    if (args.isNotEmpty()) {                                // 두 번째 프로세스: DB 커밋 바로 뒤에 죽어요
        app(args[0], args[1], args[2]).getBean<ReturnRides>().giveBack("R4") {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun getOrder() = 0
                override fun afterCommit() = Runtime.getRuntime().halt(137)
            })
        }
        return
    }
    for (way in listOf("after", "outbox")) Pg("after_commit", "returns").use { pg ->
        val topic = topic("after-commit", 1)
        for (i in 1..4) pg.run("INSERT INTO ride(tenant_id, ride_id, user_id, bike_id) VALUES ('A', ?, 'U1', 'B17')", "R$i")
        say(if (way == "after") "[커밋 뒤에 보내기]" else "[보낼 편지함]")
        app(way, pg.schema, topic).use { ctx ->
            val rides = ctx.getBean<ReturnRides>()
            fun row(what: String, ride: String, trouble: () -> Unit = {}) {
                val seen = runCatching { rides.giveBack(ride, trouble) }.fold({ "성공" }, { it.javaClass.simpleName })
                say("  %s부른 쪽이 본 것: %s", wide(what, 32), seen)
            }
            row("R1 정상", "R1")
            row("R2 메서드 안에서 예외", "R2") { error("업무 오류") }
            Thread.sleep(500)
            refuse(topic, true)
            row("R3 브로커가 받지 않음", "R3")
            Thread.sleep(500)
            refuse(topic, false)
        }
        spawn(Class.forName("ch30.AfterCommitKt"), way, pg.schema, topic).waitFor()
        say("  %s프로세스가 죽음", wide("R4 DB 커밋 바로 뒤에 죽음", 32))
        app(way, pg.schema, topic).use { Thread.sleep(1500) }                                  // 다시 켜 둬요
        val db = pg.rows("SELECT ride_id FROM ride WHERE state = 'RETURNED' ORDER BY 1")
        val sent = all(topic).map { it.key().removePrefix("A:") }.sorted()
        say("  DB에서 반납됨 %s", db)
        say("  토픽에 있음   %s   빠진 것 %s%n", sent, db - sent.toSet())
    }
}
