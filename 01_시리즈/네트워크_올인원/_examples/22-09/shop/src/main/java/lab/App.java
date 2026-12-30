package lab;

import io.github.bucket4j.*;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.RedisClient;
import io.lettuce.core.codec.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping("/bikes") String bikes() { return "7번 자전거"; }

    @Bean(destroyMethod = "shutdown") RedisClient redis() { return RedisClient.create("redis://redis:6379"); }

    /** wait: Redis의 답을 얼마나 기다리나. 정하지 않으면 Lettuce의 기본값인 60초예요 */
    @Bean ProxyManager<String> buckets(RedisClient redis, @Value("${wait:60s}") Duration wait) {
        var c = redis.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
        return Bucket4jLettuce.casBasedBuilder(c)
                .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ofSeconds(10)))
                .requestTimeout(wait).build();
    }
}

@Component
class LimitFilter extends OncePerRequestFilter {
    static final BucketConfiguration LIMIT = BucketConfiguration.builder()
            .addLimit(l -> l.capacity(20).refillGreedy(10, Duration.ofSeconds(1))).build();
    final ProxyManager<String> buckets; final boolean open;
    LimitFilter(ProxyManager<String> buckets, @Value("${open:false}") boolean open) { this.buckets = buckets; this.open = open; }

    @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a, FilterChain next) throws ServletException, IOException {
        String user = q.getHeader("X-User");                                      // 실제로는 로그인한 사용자에서 꺼내요
        ConsumptionProbe r;
        try { r = buckets.getProxy("limit:" + user, () -> LIMIT).tryConsumeAndReturnRemaining(1); }
        catch (RuntimeException e) { if (!open) throw e; next.doFilter(q, a); return; }   // 세지 못하면 통과(fail open)
        a.setHeader("X-RateLimit-Remaining", "" + r.getRemainingTokens());
        if (r.isConsumed()) { next.doFilter(q, a); return; }
        a.setHeader("Retry-After", "" + (TimeUnit.NANOSECONDS.toSeconds(r.getNanosToWaitForRefill()) + 1));
        a.sendError(429, "too many requests");
    }
}
