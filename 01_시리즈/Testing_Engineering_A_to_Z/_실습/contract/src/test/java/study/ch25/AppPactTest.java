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

/** 모바일 앱이 쓰는 것만 계약으로 적어요. 돌리면 pacts 폴더에 계약 파일이 생겨요. */
@ExtendWith(PactConsumerTestExt.class)
@PactDirectory("pacts")
@PactTestFor(providerName = "승인 API", pactVersion = PactSpecVersion.V4)
class AppPactTest {
    // #region pact
    @Pact(consumer = "모바일 앱")
    V4Pact approves(PactDslWithProvider pact) {
        return pact.given("A 지역에 B17이 있다")
                .uponReceiving("U1이 B17을 빌리는 요청")
                .method("POST").path("/tenants/A/approvals")
                .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
                        "Content-Type", "application/json")
                .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
                .willRespondWith().status(201)
                .body(new PactDslJsonBody()
                        .stringType("approvalId", "R1")             // 글자면 돼요
                        .stringMatcher("state", "HELD|WAITING", "HELD"))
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
