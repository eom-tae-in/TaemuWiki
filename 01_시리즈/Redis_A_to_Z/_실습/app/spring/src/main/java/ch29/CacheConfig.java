package ch29;

import ch28.BikeView;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;

import java.time.Duration;

import static org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair.fromSerializer;

@Configuration
@EnableCaching
public class CacheConfig {
    // #region config
    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory redis) {
        var writer = RedisCacheWriter.create(redis, w -> w
                .immediateWrites()                               // 쓰고 지우는 것을 기다려요
                .batchStrategy(BatchStrategies.scan(500)));      // 비울 때 나눠 훑어요
        var bikes = RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("lab05:v2:")                // 우리 앱, 값의 모양 번호
                .entryTtl(Duration.ofSeconds(30))
                .serializeValuesWith(fromSerializer(
                        new JacksonJsonRedisSerializer<>(BikeView.class)));
        return RedisCacheManager.builder(writer)
                .withCacheConfiguration("bikes", bikes)
                .disableCreateOnMissingCache()                   // 모르는 이름은 오류로
                .build();
    }
    // #endregion
}
