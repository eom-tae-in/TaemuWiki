package modutta.map

import io.micrometer.core.instrument.MeterRegistry
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import org.springframework.stereotype.Service
import tools.jackson.databind.json.JsonMapper

/** 지도 한 칸을 Redis에 두고 꺼내요. */
@Service
@ConditionalOnProperty("modutta.map.enabled")
class TileStore(private val redis: StringRedisTemplate, private val source: StationSource,
                private val json: JsonMapper, private val set: MapSettings, meters: MeterRegistry) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val asking = ConcurrentHashMap<String, CompletableFuture<Tile>>()
    private val reads = meters.counter("map.source.reads")
    private val served = { how: String -> meters.counter("map.tile", "from", how).increment() }

    // #region tile
    /** 새것이면 그대로, 아니면 원본에서. 안 되면 옛것이라도 줘요. null은 "모름"이에요. */
    fun tile(tenant: String, x: Int, y: Int): Tile? {
        val key = "map:v1:$tenant:$x:$y"                       // 지역이 열쇠에 꼭 들어가요
        val old = cached(key)
        if (old != null && age(old) < set.freshFor) return old.also { served("cache") }
        return try {
            askOnce(key) { source.read(tenant, x, y) }.also { served("source") }
        } catch (e: Exception) {
            log.warn("지도 원본을 못 읽었어요 {} {}", key, e.toString())
            old.also { served(if (it == null) "unknown" else "stale") }
        }
    }
    // #endregion

    // #region once
    /** 같은 칸을 함께 물으면 한 명만 원본에 다녀오고 나머지는 그 답을 나눠 받아요. */
    private fun askOnce(key: String, load: () -> Tile): Tile {
        val mine = CompletableFuture<Tile>()
        val ahead = asking.putIfAbsent(key, mine)
        if (ahead != null) return ahead.get(800, TimeUnit.MILLISECONDS)
        try {
            val now = cached(key)?.takeIf { fresh(it) }        // 기다리는 사이 앞사람이 채워 뒀을 수 있어요
                ?: load().also { reads.increment(); save(key, it) }
            mine.complete(now); return now
        } catch (e: Exception) {
            mine.completeExceptionally(e); throw e
        } finally {
            asking.remove(key, mine)
        }
    }
    // #endregion

    // #region save
    /** 더 나중에 본 것이 이미 있으면 덮지 않아요. */
    private val newerOnly = RedisScript.of("""
        local at = redis.call('HGET', KEYS[1], 'at')
        if at and tonumber(at) > tonumber(ARGV[1]) then return 0 end
        redis.call('HSET', KEYS[1], 'at', ARGV[1], 'body', ARGV[2])
        redis.call('PEXPIRE', KEYS[1], ARGV[3])
        return 1""".trimIndent(), Long::class.javaObjectType)

    private fun save(key: String, t: Tile) = quietly {
        val keep = set.keepFor.toMillis() + ThreadLocalRandom.current().nextLong(30_000)     // 함께 사라지지 않게 흩어요
        redis.execute(newerOnly, listOf(key), t.observedAt.toEpochMilli().toString(), json.writeValueAsString(t), keep.toString())
    }
    // #endregion
    private fun cached(key: String): Tile? = quietly { redis.opsForHash<String, String>().get(key, "body")?.let { json.readValue(it, Tile::class.java) } }

    /** Redis가 안 되면 없는 셈 쳐요. 지도는 느려질 뿐 멈추지 않아요. 캐시를 끄면(V1) 묻지도 않아요. */
    private fun <T> quietly(work: () -> T?): T? = if (!set.cached) null else try { work() } catch (e: Exception) { log.warn("Redis를 못 썼어요 {}", e.toString()); null }

    fun age(t: Tile): Duration = Duration.between(t.observedAt, Instant.now())
    fun fresh(t: Tile) = age(t) < set.freshFor
}
