package ch28;

import lab.Lab;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.serializer.*;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import static lab.Lab.*;

/** 같은 이름, 같은 값을 네 가지 템플릿으로 넣어요. Redis에는 무엇이 들어 있나요? */
public class FourShapes {
    static RedisTemplate<String, Object> template(LettuceConnectionFactory f, RedisSerializer<?> value) {
        // #region typed
        var t = new RedisTemplate<String, Object>();
        t.setConnectionFactory(f);
        t.setKeySerializer(RedisSerializer.string());       // 키는 언제나 글자로
        t.setHashKeySerializer(RedisSerializer.string());
        t.setValueSerializer(value);                        // 값은 정한 모양 하나로
        t.setHashValueSerializer(value);
        t.afterPropertiesSet();
        // #endregion
        return t;
    }

    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var f = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", lab.port));
            f.afterPropertiesSet(); f.start();
            var view = new BikeView(8, "HELD");

            var plain = new StringRedisTemplate(f);
            var fresh = new RedisTemplate<String, Object>(); fresh.setConnectionFactory(f); fresh.afterPropertiesSet();   // 아무것도 안 정한 것
            var json = template(f, new JacksonJsonRedisSerializer<>(BikeView.class));
            var only = BasicPolymorphicTypeValidator.builder().allowIfSubType(BikeView.class).build();
            var typed = template(f, GenericJacksonJsonRedisSerializer.builder().enableDefaultTyping(only).build());

            show(lab, "StringRedisTemplate", () -> plain.opsForValue().set("bike:B17", "8:HELD"));
            show(lab, "RedisTemplate 그대로", () -> fresh.opsForValue().set("bike:B17", view));
            show(lab, "JSON, 종류를 정해 둠", () -> json.opsForValue().set("bike:B17", view));
            show(lab, "JSON, 클래스 이름 포함", () -> typed.opsForValue().set("bike:B17", view));

            lab.cli("FLUSHDB"); fresh.opsForValue().set("bike:B17", view);
            say("RedisTemplate 그대로 넣은 것을 StringRedisTemplate으로 읽기: %s", plain.opsForValue().get("bike:B17"));
            fresh.opsForHash().put("bike:B18", "count", 7);
            say("그대로 넣은 Hash의 칸 이름: %s", lab.sh("docker", "exec", lab.container, "sh", "-c", "redis-cli --no-raw EVAL \"return redis.call('HKEYS', redis.call('KEYS', '*B18*')[1])\" 0").strip());
            say("그 칸에 1 더하기: %s", told(() -> fresh.opsForHash().increment("bike:B18", "count", 1)));
            plain.opsForHash().put("bike:B19", "count", "7");
            say("글자로 넣은 칸에 1 더하기: %s", told(() -> plain.opsForHash().increment("bike:B19", "count", 1)));
            f.destroy();
        }
    }
    static void show(Lab lab, String name, Runnable put) {
        lab.cli("FLUSHDB"); put.run();
        String key = lab.sh("docker", "exec", lab.container, "sh", "-c", "redis-cli --no-raw KEYS '*'").strip().replaceFirst("^1\\) ", "");
        String value = lab.sh("docker", "exec", lab.container, "sh", "-c", "redis-cli --no-raw EVAL \"return redis.call('GET', redis.call('KEYS','*')[1])\" 0").strip();
        String size = lab.sh("docker", "exec", lab.container, "sh", "-c", "redis-cli EVAL \"return redis.call('STRLEN', redis.call('KEYS','*')[1])\" 0").strip();
        say("%s\n   키 %s\n   값 %s바이트 %s", name, key, size, value.length() > 100 ? value.substring(0, 70) + "…" : value);
    }
}
