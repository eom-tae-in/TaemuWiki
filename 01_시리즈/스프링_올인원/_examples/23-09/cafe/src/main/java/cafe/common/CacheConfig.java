package cafe.common;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)   // 트랜잭션보다 바깥. 기억해 둔 답을 주려고 DB 연결을 빌리지 않게
public class CacheConfig {
}
