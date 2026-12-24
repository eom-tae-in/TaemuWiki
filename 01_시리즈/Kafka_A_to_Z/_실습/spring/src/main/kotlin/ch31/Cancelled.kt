package ch31

import kotlinx.coroutines.*
import kotlinx.coroutines.future.await
import lab.Lab.*
import org.springframework.beans.factory.getBean

/** 기다리기를 취소하면 보낸 것도 취소될까요? 토픽을 직접 봐요. */
fun main() {
    val topic = topic("cancel", 1)
    sendApp("--spring.kafka.producer.properties.linger.ms=300").use { app ->           // 묶음을 0.3초 모아요
        val kafka = app.getBean<SendApp>().kafka
        kafka.partitionsFor(topic)
        runBlocking {
            // #region cancel
            try {
                withTimeout(50) {                              // 0.05초만 기다리고 포기해요
                    kafka.send(topic, "A:R1", "E1,200").await()
                }
            } catch (e: TimeoutCancellationException) {
                say("기다리기를 포기함: %s", e.javaClass.simpleName)
            }
            // #endregion
            say("그때 토픽에 있는 것 %d건", end(topic, 0))
            delay(1000)
            say("1초 뒤 토픽에 있는 것 %d건", end(topic, 0))
        }

        // #region swallow
        runBlocking {
            for (careful in listOf(false, true)) {
                var rounds = 0
                val job = launch {
                    while (rounds < 5) {
                        val r = runCatching { delay(100) }          // 여기서 취소가 와요
                        if (careful) r.exceptionOrNull()
                            ?.let { if (it is CancellationException) throw it }
                        rounds++
                    }
                }
                delay(50); job.cancelAndJoin()
                say("%s취소한 뒤 더 돈 횟수 %d", wide(if (careful) "취소는 다시 던짐" else "runCatching이 삼킴", 22), rounds)
            }
        }
        // #endregion
    }
}
