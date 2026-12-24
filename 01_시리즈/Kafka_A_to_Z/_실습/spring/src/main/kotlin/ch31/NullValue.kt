package ch31

import java.util.concurrent.CopyOnWriteArrayList
import lab.Lab.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.beans.factory.getBean
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.context.annotation.Bean
import org.springframework.util.backoff.FixedBackOff

/** 값이 없는 레코드(삭제 표시, tombstone)가 오면 코틀린 리스너에서 무슨 일이 일어날까요? */
val seen = CopyOnWriteArrayList<Pair<String, String>>()

@EnableAutoConfiguration
class NullApp {
    // #region listeners
    @KafkaListener(id = "record", topics = ["\${topic}"])
    fun record(r: ConsumerRecord<String, String>) =
        ok("ConsumerRecord<String, String>", r.value().length)      // 컴파일은 돼요

    @KafkaListener(id = "record-null", topics = ["\${topic}"])
    fun recordNull(r: ConsumerRecord<String, String?>) =
        ok("ConsumerRecord<String, String?>", r.value()?.length ?: 0)

    @KafkaListener(id = "value", topics = ["\${topic}"])
    fun value(v: String) = ok("String", v.length)

    @KafkaListener(id = "value-null", topics = ["\${topic}"])
    fun valueNull(v: String?) = ok("String?", v?.length ?: 0)

    @KafkaListener(id = "value-optional", topics = ["\${topic}"])
    fun valueOptional(@Payload(required = false) v: String?) =
        ok("@Payload(required=false) String?", v?.length ?: 0)
    // #endregion

    private fun ok(which: String, length: Int) { seen += which to "받음, 길이 $length" }

    /** 실패하면 되풀이하지 않고, 무엇 때문인지 적어 둬요. */
    @Bean
    fun errors() = DefaultErrorHandler({ r, e ->
        var c: Throwable = e; while (c.cause != null) c = c.cause!!
        seen += "실패" to c.javaClass.simpleName
    }, FixedBackOff(0, 0))
}

fun main() {
    val topic = topic("null", 1)
    producer().use { p -> p.send(org.apache.kafka.clients.producer.ProducerRecord(topic, 0, "A:B17", null)).get() }
    val names = listOf("record", "record-null", "value", "value-null", "value-optional")
    SpringApplicationBuilder(NullApp::class.java).properties("logging.level.root=off", "spring.kafka.listener.auto-startup=false").run("--topic=$topic").use { app ->
        val all = app.getBean<org.springframework.kafka.config.KafkaListenerEndpointRegistry>()
        val declared = listOf("ConsumerRecord<String, String>", "ConsumerRecord<String, String?>", "String", "String?", "@Payload(required=false) String?")
        for ((i, name) in names.withIndex()) {
            seen.clear()
            val c = all.getListenerContainer(name)!!
            c.start(); await(15, name) { seen.isNotEmpty() }; c.stop()
            say("%s%s", wide(declared[i], 34), if (seen[0].first == "실패") "실패  " + seen[0].second else seen[0].second)
        }
    }
}
