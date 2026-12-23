package cafe.support;

import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** 시험용 열쇠는 그때그때 만들어요. 저장소에 개인 키가 하나도 없게요. */
@TestConfiguration(proxyBeanMethods = false)
public class SigningKey {
    @Bean
    DynamicPropertyRegistrar privateKey() throws GeneralSecurityException {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(generator.generateKeyPair().getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
        return registry -> registry.add("cafe.jwt.private-key", () -> pem);
    }
}
