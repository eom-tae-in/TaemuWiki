package bike;

import bike.approval.Ids;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.*;

import java.util.UUID;

@Configuration
class ServiceConfig {
    @Bean @ConditionalOnMissingBean
    Ids ids() { return () -> UUID.randomUUID().toString().replace("-", "").substring(0, 24); }
}
