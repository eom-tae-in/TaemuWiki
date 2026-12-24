package ch31

import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.delay
import lab.Lab.*
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.kafka.annotation.KafkaListener

/** suspend 리스너는 앞의 일이 끝나기 전에 다음 것을 시작해요. 끝난 순서를 봐요. */
val log = CopyOnWriteArrayList<String>()

// #region listeners
@EnableAutoConfiguration
class Blocking {
    @KafkaListener(topics = ["\${topic}"], groupId = "\${group}")
    fun on(v: String) { Thread.sleep(work(v)); log += v }
}

@EnableAutoConfiguration
class Suspending {
    @KafkaListener(topics = ["\${topic}"], groupId = "\${group}")
    suspend fun on(v: String) { delay(work(v)); log += v }
}

/** E1이 가장 오래 걸려요. */
fun work(v: String) = when (v) { "E1" -> 600L; "E2" -> 300L; else -> 50L }
// #endregion

fun main() {
    for ((name, config) in listOf("fun on(v)" to Blocking::class.java, "suspend fun on(v)" to Suspending::class.java)) {
        val topic = topic("suspend", 1); val group = group("suspend"); log.clear()
        producer().use { p -> for (i in 1..3) send(p, topic, 0, "A:R1", "E$i") }
        SpringApplicationBuilder(config).run("--topic=$topic", "--group=$group").use {
            await(20, "첫 번째") { log.size == 1 }
            val first = saved(group, topic, 0)
            await(20, "세 건") { saved(group, topic, 0) == 3L }
            say("%s끝난 순서 %s, 하나 끝났을 때 저장된 위치 %s, 마지막 %d", wide(name, 20), log, first ?: "없음", saved(group, topic, 0))
        }
    }
}
