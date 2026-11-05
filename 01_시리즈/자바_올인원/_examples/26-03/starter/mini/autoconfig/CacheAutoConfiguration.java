package mini.autoconfig;

import mini.Annotations.Bean;
import mini.Annotations.ConditionalOnMissingBean;
import mini.Annotations.ConditionalOnProperty;
import mini.Annotations.Configuration;

/** mini.cache.enabled가 true이거나 아예 없으면 캐시를 켜 줘요. */
@Configuration
@ConditionalOnProperty(name = "mini.cache.enabled", matchIfMissing = true)
public class CacheAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(SimpleCache.class)
    public SimpleCache cache() {
        return new SimpleCache();
    }
}
