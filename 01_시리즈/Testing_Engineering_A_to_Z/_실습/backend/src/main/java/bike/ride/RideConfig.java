package bike.ride;

import org.springframework.context.annotation.*;

import java.time.Clock;
import java.util.UUID;

@Configuration @Profile("ride")
class RideConfig {
    @Bean Clock clock() { return Clock.systemUTC(); }
    @Bean Ids ids() { return kind -> kind + UUID.randomUUID().toString().replace("-", "").substring(0, 20); }
}
