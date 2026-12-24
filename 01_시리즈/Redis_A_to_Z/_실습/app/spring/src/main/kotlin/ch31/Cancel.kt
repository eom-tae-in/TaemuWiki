package ch31

import kotlinx.coroutines.*
import kotlinx.coroutines.reactor.awaitSingle
import lab.Lab
import lab.Relay
import org.springframework.data.redis.connection.RedisStandaloneConfiguration
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.ReactiveStringRedisTemplate
import org.springframework.data.redis.core.StringRedisTemplate
import java.time.Duration

/** 기다리기를 그만두면 Redis의 일도 취소되나요? 오가는 데 0.6초 걸리는 길에서 봐요. */
fun main() {
    Lab.redis().use { lab ->
        Relay(lab.port, 0).use { road ->
            val factory = LettuceConnectionFactory(RedisStandaloneConfiguration("127.0.0.1", road.port()))
            factory.afterPropertiesSet(); factory.start()
            val blocking = StringRedisTemplate(factory); val redis = ReactiveStringRedisTemplate(factory)
            blocking.opsForValue().set("warm", "1"); redis.opsForValue().get("warm").block()
            road.delay(300_000)
            fun left(key: String): String? { Thread.sleep(700); return lab.cli("GET", key).ifEmpty { "없음" } }
            fun timed(work: () -> Unit): String { val t = System.nanoTime(); val r = Lab.told { work(); "끝남" }; val ms = (System.nanoTime() - t) / 1_000_000; return "${if (ms < 300) "0.1초쯤" else "0.6초쯤"}에 $r" }

            // #region suspend
            val a = timed {
                runBlocking {
                    withTimeout(100) { redis.opsForValue().increment("a").awaitSingle() }
                }
            }
            // #endregion
            println("코루틴, 기다릴 수 있는 호출:  $a, Redis의 값 ${left("a")}")
            // #region blocking
            val b = timed {
                runBlocking {
                    withTimeout(100) {
                        withContext(Dispatchers.IO) { blocking.opsForValue().increment("b") }
                    }
                }
            }
            // #endregion
            println("코루틴, 스레드를 막는 호출:   $b, Redis의 값 ${left("b")}")
            val c = timed { redis.opsForValue().increment("c").timeout(Duration.ofMillis(100)).block() }
            println("Reactor의 timeout:            $c, Redis의 값 ${left("c")}")

            runBlocking {
                // #region swallow
                var tries = 0
                val job = launch {
                    repeat(5) { tries++; runCatching { redis.opsForValue().get("warm").awaitSingle() } }
                }
                delay(100); job.cancelAndJoin()                 // 그만하라고 했는데
                println("runCatching으로 감싼 반복: 취소한 뒤에도 ${tries}번째까지 돌아요")
                var honest = 0
                val good = launch {
                    repeat(5) {
                        honest++
                        try { redis.opsForValue().get("warm").awaitSingle() }
                        catch (stop: CancellationException) { throw stop }   // 취소는 다시 던져요
                        catch (e: Exception) { /* Redis 오류만 여기서 다뤄요 */ }
                    }
                }
                delay(100); good.cancelAndJoin()
                println("취소를 다시 던지는 반복:   ${honest}번째에서 멈춰요")
                // #endregion
            }
            road.delay(0); factory.destroy()
        }
    }
}
