package ch32

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import lab.Lab.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.annotation.Bean
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.ExponentialBackOff
import org.springframework.util.backoff.FixedBackOff

// #region kinds
/** 던지는 실패는 셋. 기다리면 나아지는지가 서로 달라요. */
sealed class Trouble(why: String) : RuntimeException(why)
class Busy(why: String) : Trouble(why)         // 잠깐의 장애: 기다리면 돼요
class Unreadable(why: String) : Trouble(why)   // 잘못된 내용: 백 번 해도 같아요
class NoAnswer(why: String) : Trouble(why)     // 결과를 몰라요: 먼저 물어봐요

/** 업무상 거절은 실패가 아니라 결과예요. 던지지 않고 돌려줘요. */
sealed interface Outcome
data class Paid(val points: Int) : Outcome
data class Rejected(val why: String) : Outcome
// #endregion

object World {
    @Volatile var dbBackAt = 0L
    val partner = ConcurrentHashMap<String, Int>()          // 협력사가 실제로 받은 횟수
    val calls = ConcurrentHashMap<String, Int>()
    val done = ConcurrentHashMap<String, Outcome>()
    val kept = CopyOnWriteArrayList<String>()
    @Volatile var asks = false

    // #region pay
    fun pay(ride: String, minutes: String): Outcome {
        val used = minutes.toIntOrNull()
            ?: throw Unreadable("이용 시간이 숫자가 아니에요")
        if (used > 180) return Rejected("180분을 넘겨 점수가 없어요")
        if (System.currentTimeMillis() < dbBackAt) throw Busy("DB에 못 붙어요")
        if (ride == "R13") tellPartner(ride)
        return Paid(200)
    }

    fun tellPartner(ride: String) {
        if (asks && partner.containsKey(ride)) return               // 이미 받았는지 먼저 물어요
        val times = partner.merge(ride, 1, Int::plus)       // 협력사는 받았는데
        if (times == 1) throw NoAnswer("답이 오다가 끊겼어요")  // 우리는 몰라요
    }
    // #endregion
}

@EnableAutoConfiguration
open class PayApp {
    @KafkaListener(topics = ["\${topic}"], groupId = "\${group}")
    fun on(r: ConsumerRecord<String, String>) {
        World.calls.merge(r.key(), 1, Int::plus)
        World.done[r.key()] = World.pay(r.key(), r.value())
    }
    fun keep(r: ConsumerRecord<*, *>) { World.kept += r.key() as String }
}

// #region same
open class SameForAll : PayApp() {
    @Bean open fun errorHandler() =
        DefaultErrorHandler({ r, _ -> keep(r) }, FixedBackOff(500, 2))   // 모두 세 번
}
// #endregion

// #region each
open class EachItsOwn : PayApp() {
    @Bean open fun errorHandler() =
        DefaultErrorHandler({ r, _ -> keep(r) }, FixedBackOff(0, 0)).apply {
            setBackOffFunction { _, e ->
                when (e) {
                    is Busy -> ExponentialBackOff(200, 2.0)       // 될 때까지,
                        .apply { maxInterval = 1000 }             // 길어도 1초마다
                    is NoAnswer -> FixedBackOff(500, 3)           // 물어보며 세 번 더
                    else -> null                                  // 바로 격리
                }
            }
        }
}
// #endregion

fun main() {
    for ((what, config, asks) in listOf(
        Triple("모두 세 번씩", SameForAll::class.java, false), Triple("종류마다 다르게", EachItsOwn::class.java, true))) {
        World.run { partner.clear(); calls.clear(); done.clear(); kept.clear() }; World.asks = asks
        val topic = topic("kinds", 1); val group = group("kinds")
        SpringApplicationBuilder(config).run("--topic=$topic", "--group=$group").use {
            await(20, "맡음") { PoisonPill.assigned(group) == 1 }
            World.dbBackAt = System.currentTimeMillis() + 4000                       // DB가 4초 동안 안 돼요
            producer().use { p -> for (i in 1..20) send(p, topic, 0, "R$i", when (i) { 5 -> "사십 분"; 9 -> "200"; else -> "40" }) }
            await(40, "모두 읽음") { saved(group, topic, 0) == 20L }
            val paid = World.done.count { it.value is Paid }; val no = World.done.filterValues { it is Rejected }.keys
            say("[%s]", what)
            say("  지급 %d건, 업무상 거절 %s, 격리 %s", paid, no, World.kept)
            say("  부른 횟수: 멀쩡한 R1 %d번, 내용이 깨진 R5 %d번, 거절된 R9 %d번", World.calls["R1"], World.calls["R5"], World.calls["R9"])
            say("  협력사가 R13을 받은 횟수 %d번%n", World.partner["R13"] ?: 0)
        }
    }
    System.exit(0)
}
