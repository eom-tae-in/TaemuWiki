package cafe.support;

import java.io.IOException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

@TestConfiguration(proxyBeanMethods = false)
public class FakeKakaoConfig {
    @Bean
    FakeKakao fakeKakao() throws IOException {
        return new FakeKakao();
    }

    @Bean
    DynamicPropertyRegistrar kakaoUrls(FakeKakao kakao) {
        return registry -> {
            registry.add("KAKAO_AUTH_URL", kakao::url);
            registry.add("KAKAO_API_URL", kakao::url);
        };
    }
}
