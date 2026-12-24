package moduta.platform

import io.micrometer.core.instrument.MeterRegistry
import moduta.contract.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.*
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.TransientDataAccessException
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.*
import org.springframework.kafka.listener.*
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.util.backoff.FixedBackOff

/** 토픽의 주인만 토픽을 만들어요. 여러 서비스가 저마다 만들면 설정이 갈라져요. */
@Configuration
class Topics(@Value("\${moduta.replicas}") private val replicas: Int) {
    private fun topic(name: String, vararg settings: Pair<String, String>) = TopicBuilder.name(name).partitions(3).replicas(replicas)
        .config("min.insync.replicas", if (replicas >= 3) "2" else "1").configs(settings.toMap()).build()

    // #region topics
    @Bean @Profile("rental")
    fun rentalTopics() = KafkaAdmin.NewTopics(
        topic(RETURNS, "retention.ms" to "604800000"),       // 7일
        topic(BIKES, "cleanup.policy" to "compact"),         // 자전거마다 마지막 상태
    )
    @Bean @Profile("rewards")
    fun rewardTopics() = KafkaAdmin.NewTopics(
        topic("$RETURNS-dlt", "retention.ms" to "1209600000") // 격리는 더 오래 14일
    )
    // #endregion
}

@Configuration
class Errors(@Value("\${moduta.wait-for-db}") private val waitForDb: Boolean) {
    // #region errors
    /** 읽을 수 없는 것은 바로, 나머지는 세 번 더 해 보고 격리해요. 우리 DB가 없으면 기다려요. */
    @Bean @Profile("rewards")
    fun errorHandler(kafka: KafkaTemplate<String, String>, meters: MeterRegistry)
        : CommonErrorHandler {
        val toDlt = DeadLetterPublishingRecoverer(kafka)     // 답까지 확인해요(기본)
        val waits = ExponentialBackOffWithMaxRetries(3)
            .apply { initialInterval = 200; multiplier = 2.0 }
        return DefaultErrorHandler({ record, why ->
            toDlt.accept(record, null, why)
            meters.counter("moduta.quarantined").increment() // 격리에 성공한 뒤에 세요
        }, waits).apply {
            addNotRetryableExceptions(BrokenContract::class.java)
            setBackOffFunction { _, why -> if (dbIsAway(why)) everySecond else null }
        }
    }
    // #endregion

    // #region away
    /** 레코드가 아니라 우리 DB가 문제인가요? 그러면 옮겨 봐야 다음 것도 실패해요. */
    private fun dbIsAway(why: Throwable) = waitForDb &&
        generateSequence(why) { it.cause }.any {
            it is CannotCreateTransactionException          // 연결을 못 얻었어요
                || it is DataAccessResourceFailureException // 쓰던 연결이 끊겼어요
                || it is TransientDataAccessException       // 잠금 다툼처럼 곧 나아요
        }
    private val everySecond = FixedBackOff(1000, Long.MAX_VALUE)
    // #endregion

    /** 나머지 소비자는 끝없이 다시 해요. 통계와 지도는 하나를 건너뛰면 틀린 채로 남기 때문이에요. */
    @Bean @Profile("stats | maps | notify | desk")
    fun keepTrying(): CommonErrorHandler = DefaultErrorHandler(everySecond)
}
