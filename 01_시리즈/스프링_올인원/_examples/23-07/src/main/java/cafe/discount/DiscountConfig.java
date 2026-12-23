package cafe.discount;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(DiscountProperties.class)
public class DiscountConfig {
    private static final Logger log = LoggerFactory.getLogger(DiscountConfig.class);

    @Bean
    public DiscountPolicy discountPolicy(DiscountProperties properties) {
        DiscountPolicy policy = switch (properties.policy()) {
            case FIXED -> new FixedDiscountPolicy();
            case RATE -> new RateDiscountPolicy(properties.ratePercent());
        };
        log.info("할인 정책: {}", policy.getClass().getSimpleName());
        return policy;
    }
}
