package cafe.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** 통합 테스트는 모두 이 설정 하나를 써요. 설정이 같으면 컨텍스트와 DB도 하나만 떠요. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "cafe.order.unpaid-check=1h", "server.servlet.session.cookie.secure=false",
        "management.server.port=0", "cafe.outbox.interval=50ms", "cafe.settlement.cron=-",
        "KAKAO_REST_API_KEY=test-key", "KAKAO_CLIENT_SECRET=test-secret"})
@ActiveProfiles("kakao")
@AutoConfigureRestTestClient
@Import({PostgresContainer.class, KafkaBroker.class, FakeKakaoConfig.class, SigningKey.class, FakeNotifier.class, FakePayments.class, TestData.class})
public @interface IntegrationTest {
}
