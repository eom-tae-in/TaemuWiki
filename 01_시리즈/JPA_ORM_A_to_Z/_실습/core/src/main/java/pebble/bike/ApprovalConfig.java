package pebble.bike;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ApprovalConfig {

    @Bean @ConditionalOnMissingBean
    ApprovalProbe approvalProbe() { return new ApprovalProbe() {}; }

    /** 승인 번호는 24자 이내예요. UUID에서 앞의 24자리(96비트)만 써요. */
    @Bean @ConditionalOnMissingBean
    ApprovalNumbers approvalNumbers() { return () -> UUID.randomUUID().toString().replace("-", "").substring(0, 24); }
}
