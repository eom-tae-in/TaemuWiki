package study.ch25;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.*;
import au.com.dius.pact.consumer.junit5.*;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

/** 다음에 낼 앱. 언제까지 열어야 하는지도 화면에 보여줘요. */
@ExtendWith(PactConsumerTestExt.class)
@PactDirectory("pacts")
@PactTestFor(providerName = "승인 API", pactVersion = PactSpecVersion.V4)
class NextAppPactTest {
    // #region pact
    @Pact(consumer = "다음 앱")
    V4Pact approves(PactDslWithProvider pact) {
        return pact.given("A 지역에 B17이 있다")
                .uponReceiving("다음 앱이 B17을 빌리는 요청")
                .method("POST").path("/tenants/A/approvals")
                .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
                        "Content-Type", "application/json")
                .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
                .willRespondWith().status(201)
                .body(new PactDslJsonBody()
                        .stringType("approvalId", "R1")             // 글자면 돼요
                        .stringMatcher("state", "HELD|WAITING", "HELD")
                        .stringType("unlockBy", "12:10"))           // 새로 필요한 필드
                .toPact(V4Pact.class);
    }
    // #endregion
    // #region test
    @Test void 승인_번호를_화면에_보여준다(MockServer server) throws Exception {
        var screen = AppClient.approve(server.getUrl(), "B17");
        assertEquals("승인 R1, 잠금을 여는 중", screen);
    }
    // #endregion
}
