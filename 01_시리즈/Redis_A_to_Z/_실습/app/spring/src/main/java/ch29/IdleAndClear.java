package ch29;

import lab.Lab;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import java.time.Duration;

import static lab.Lab.*;

/** 읽을 때마다 유효기간이 늘어나나요? 캐시를 통째로 비우면 어떤 명령이 나가나요? */
public class IdleAndClear {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var f = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", lab.port)); f.afterPropertiesSet(); f.start();
            // #region idle
            var thirty = RedisCacheConfiguration.defaultCacheConfig()
                    .entryTtl(Duration.ofSeconds(30));          // 넣은 때부터 30초
            var idle = thirty.enableTimeToIdle();               // 읽을 때마다 다시 30초
            // #endregion
            var writer = RedisCacheWriter.nonLockingRedisCacheWriter(f);
            for (var c : new Object[][]{{"넣은 때부터 (TTL)", thirty}, {"읽을 때마다 (TTI)", idle}}) {
                var cache = RedisCacheManager.builder(writer).cacheDefaults((RedisCacheConfiguration) c[1]).build().getCache("bikes");
                cache.put("B17", "HELD"); pause(1500); cache.get("B17");
                long left = Long.parseLong(lab.cli("PTTL", "bikes::B17"));
                say("%s: 1.5초 뒤 읽고 나서 남은 시간 %s", c[0], left > 29_000 ? "30초 가까이" : "28.5초쯤");
            }
            for (int i = 0; i < 2000; i++) lab.cmd().set("bikes::" + i, "x");
            clear(lab, "기본값", RedisCacheWriter.nonLockingRedisCacheWriter(f));
            for (int i = 0; i < 2000; i++) lab.cmd().set("bikes::" + i, "x");
            // #region scan
            var scanning = RedisCacheWriter.nonLockingRedisCacheWriter(f,
                    BatchStrategies.scan(500));                 // 500개씩 나눠 훑어요
            // #endregion
            clear(lab, "scan(500)", scanning);
            f.destroy();
        }
    }
    static void clear(Lab lab, String name, RedisCacheWriter w) {
        lab.cli("CONFIG", "RESETSTAT");
        RedisCacheManager.builder(w).build().getCache("bikes").clear();
        var used = lab.cli("INFO", "commandstats").lines().filter(l -> l.matches("cmdstat_(keys|scan|del|unlink):.*")).map(l -> l.replaceAll("cmdstat_(\\w+):calls=(\\d+).*", "$1 $2번")).sorted().toList();
        say("통째로 비우기, %s: %s, 남은 키 %s", name, used, lab.cli("DBSIZE"));
    }
}
