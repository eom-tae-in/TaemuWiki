package ch31

import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.future.await
import kotlinx.coroutines.runBlocking
import lab.Lab.*
import org.springframework.beans.factory.getBean
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult

@EnableAutoConfiguration
class SendApp(val kafka: KafkaTemplate<String, String>)

fun sendApp(vararg settings: String) = SpringApplicationBuilder(SendApp::class.java).properties("logging.level.root=off").run(*settings)

/** 같은 실패를 세 가지로 기다려요. 잡히는 예외의 종류가 달라요. */
fun main() {
    val topic = topic("wait", 1, "max.message.bytes=1000")             // 브로커가 2KB짜리를 거절해요
    sendApp().use { app ->
        val kafka = app.getBean<SendApp>().kafka
        fun send(): CompletableFuture<SendResult<String, String>> = kafka.send(topic, "A:R1", "x".repeat(2_000))

        // #region wait
        val waits: List<Pair<String, suspend () -> Unit>> = listOf(
            "자바   future.get()" to { send().get() },
            "자바   future.join()" to { send().join() },
            "코틀린 future.await()" to { send().await() },
        )
        runBlocking {
            for ((how, wait) in waits)
                try { wait() } catch (e: Exception) {
                    say("%s%s  원인 %s", wide(how, 26), wide(e.javaClass.simpleName, 26),
                        e.cause?.javaClass?.simpleName)
                }
        }
        // #endregion
    }
}
