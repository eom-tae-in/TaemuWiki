package ch36

import lab.Lab.*
import org.apache.kafka.common.serialization.Serdes
import org.apache.kafka.streams.*
import org.apache.kafka.streams.kstream.*
import org.apache.kafka.streams.state.*
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.annotation.Bean
import org.springframework.kafka.annotation.EnableKafkaStreams
import org.springframework.kafka.config.StreamsBuilderFactoryBean
import org.springframework.beans.factory.annotation.Value

// #region app
@EnableAutoConfiguration
@EnableKafkaStreams                                   // StreamsBuilder를 만들고 켜고 꺼 줘요
open class StreamsApp {
    @Bean
    open fun returned(builder: StreamsBuilder,
                      @Value("\${topic}") topic: String): KTable<String, Long> =
        builder.stream<String, String>(topic)
            .groupByKey()
            .reduce { first, _ -> first }             // 대여마다 첫 반납만
            .groupBy { ride, first ->
                KeyValue(ride.substringBefore(":"), first)
            }
            .count(Materialized.`as`("returned"))
}
// #endregion

fun main() {
    val topic = topic("boot-returns", 1); val app = group("boot")
    producer().use { p -> listOf("A:R1" to "E1", "A:R1" to "E2", "B:R1" to "E3").forEach { (k, v) -> send(p, topic, 0, k, v) } }
    SpringApplicationBuilder(StreamsApp::class.java).properties("logging.level.root=off").run(
        "--topic=$topic", "--spring.kafka.streams.application-id=$app",
        "--spring.kafka.streams.properties.default.key.serde=" + Serdes.StringSerde::class.java.name, "--spring.kafka.streams.properties.default.value.serde=" + Serdes.StringSerde::class.java.name,
        "--spring.kafka.streams.properties.commit.interval.ms=200", "--spring.kafka.streams.state-dir=" + System.getenv("RUN") + "/streams",
    ).use { context ->
        val streams = context.getBean(StreamsBuilderFactoryBean::class.java)
        await(60, "켜지기") { streams.kafkaStreams!!.state() == KafkaStreams.State.RUNNING }    // 그 전에 물으면 InvalidStateStoreException
        // #region ask
        val store = streams.kafkaStreams!!.store(
            StoreQueryParameters.fromNameAndType(
                "returned", QueryableStoreTypes.keyValueStore<String, Long>()))
        // #endregion
        await(60, "마지막에 보낸 B까지 세기") { store.get("B") != null }
        say("그룹 이름 %s", app.substringBeforeLast("-")); say("반납한 대여의 수 A=%s, B=%s", store.get("A"), store.get("B"))
    }
}
