package ch28

import lab.Lab
import org.springframework.data.redis.connection.RedisStandaloneConfiguration
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.StringRedisTemplate
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue
import java.time.Duration

// #region kotlin
data class Bike(
    val version: Int,
    val state: String,
    val battery: Int = 100,          // 새로 더한 칸에 기본값
)

class BikeCache(
    private val redis: StringRedisTemplate,
    private val json: JsonMapper,
) {
    private fun key(tenant: String, bike: String) = "lab05:v2:{$tenant:$bike}:view"

    fun put(tenant: String, bike: String, value: Bike) {
        val text = json.writeValueAsString(value)
        redis.opsForValue().set(key(tenant, bike), text, Duration.ofSeconds(30))
    }

    fun find(tenant: String, bike: String): Bike? =   // 없으면 null
        redis.opsForValue().get(key(tenant, bike))?.let { json.readValue<Bike>(it) }
}
// #endregion

fun main() {
    Lab.redis().use { lab ->
        val factory = LettuceConnectionFactory(RedisStandaloneConfiguration("127.0.0.1", lab.port))
        factory.afterPropertiesSet(); factory.start()
        val redis = StringRedisTemplate(factory)
        val cache = BikeCache(redis, JsonMapper.builder().addModule(kotlinModule()).build())
        println("없는 키: ${cache.find("A", "B17")}")
        cache.put("A", "B17", Bike(8, "HELD", 90))
        println("CLI로 본 값: ${lab.cli("GET", "lab05:v2:{A:B17}:view")}")
        println("읽은 값: ${cache.find("A", "B17")}")
        redis.opsForValue().set("lab05:v2:{A:B18}:view", """{"version":7,"state":"AVAILABLE"}""")
        println("battery 칸이 없던 옛값: ${cache.find("A", "B18")}")
        factory.destroy()
    }
}
