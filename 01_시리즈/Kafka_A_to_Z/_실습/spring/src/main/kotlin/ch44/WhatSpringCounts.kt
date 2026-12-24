package ch44

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import lab.Lab
import lab.Lab.say
import lab.Lab.wide
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.annotation.Bean
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff

/** 지표 등록소를 하나 두면 Spring이 알아서 세 주는 것과, 우리가 직접 세야 하는 것 */
@EnableAutoConfiguration
class CountedApp {
    @Bean fun registry(): MeterRegistry = SimpleMeterRegistry()       // 운영에서는 Actuator가 만들어 줘요

    @KafkaListener(id = "rewards", topics = ["\${topic}"])
    fun on(r: ConsumerRecord<String, String>) {
        if (r.value().startsWith("E4")) error("규칙이 없는 반납")
    }

    // #region own
    @Bean
    fun errorHandler(
        kafka: KafkaTemplate<Any, Any>, registry: MeterRegistry
    ): DefaultErrorHandler {
        val toDlt = DeadLetterPublishingRecoverer(kafka)
        return DefaultErrorHandler({ record, why ->
            toDlt.accept(record, null, why)
            registry.counter("rewards.quarantined", "topic", record.topic())
                .increment()                               // 보낸 다음에 우리가 세요
        }, FixedBackOff(100, 2))
    }
    // #endregion
}

fun main() {
    val topic = Lab.topic("counts", 1); Lab.exact("$topic-dlt", 1)
    SpringApplicationBuilder(CountedApp::class.java).properties("logging.level.root=off", "spring.kafka.consumer.auto-offset-reset=earliest").run("--topic=$topic").use { app ->
        Lab.producer().use { p -> for (i in 1..10) Lab.send(p, topic, 0, "A:R$i", "E$i,200") }
        Lab.await(20, "열 건을 지나감") { Lab.saved("rewards", topic, 0) == 10L }; Thread.sleep(500)
        val m = app.getBean(MeterRegistry::class.java)
        say("반납 10건, E4는 세 번 해도 안 돼서 격리"); say("")
        say("%s%s%s", wide("지표", 44), wide("값", 8), "누가 세나")
        // #region read
        for (result in listOf("success", "failure")) {
            val timer = m.get("spring.kafka.listener").tag("result", result).timer()
            say("%s%s%s", wide("spring.kafka.listener{result=$result}", 44), wide(timer.count(), 8), "리스너 컨테이너")
        }
        val lag = m.get("kafka.consumer.fetch.manager.records.lag.max").gauge()
        // #endregion
        say("%s%s%s", wide("kafka.consumer…records.lag.max", 44), wide("%.0f".format(lag.value()), 8), "Kafka 클라이언트")
        say("%s%s%s", wide("rewards.quarantined", 44), wide("%.0f".format(m.get("rewards.quarantined").counter().count()), 8), "우리가 더한 것")
        say("%s%s%s", wide("격리 토픽에 실제로 있는 것", 44), wide(Lab.end("$topic-dlt", 0), 8), "브로커에 물음")
        say(""); say("이름에 dlt나 recover가 든, 저절로 생긴 지표 → %d개", m.meters.count { it.id.name.contains("dlt") || it.id.name.contains("recover") })
    }
}
