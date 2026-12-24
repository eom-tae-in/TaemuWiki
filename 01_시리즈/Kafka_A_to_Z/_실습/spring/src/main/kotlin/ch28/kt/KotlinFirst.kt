package ch28.kt

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit.SECONDS
import lab.Lab.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.beans.factory.getBean
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaTemplate

/** FirstApp과 같은 앱을 코틀린으로 썼어요. */
// #region app
const val TOPIC = "lab06-boot-kotlin"
val got = CompletableFuture<String>()

@SpringBootApplication
class KotlinFirst(val template: KafkaTemplate<String, String>) {   // Boot가 넣어 줘요
    @Bean
    fun returns() = TopicBuilder.name(TOPIC).partitions(1).replicas(1).build()

    @KafkaListener(topics = [TOPIC], groupId = "rewards-kotlin")
    fun onReturn(r: ConsumerRecord<String, String>) {
        got.complete("${r.key()}|${r.value()}")
    }
}

fun main(args: Array<String>) {
    runApplication<KotlinFirst>(*args).use { app ->
        val sent = app.getBean<KotlinFirst>()
            .template.send(TOPIC, "A:R1", "E1,200").get(20, SECONDS)
        say("보냄   ${sent.recordMetadata}")
        say("받음   ${got.get(35, SECONDS)}")
        await(15, "위치 저장") { saved("rewards-kotlin", TOPIC, 0) != null }
        say("저장한 위치   ${saved("rewards-kotlin", TOPIC, 0)}")
    }
}
// #endregion
