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

/** 정산 서비스는 자전거 번호와 버전을 써요. 같은 API인데 쓰는 필드가 달라요. */
@ExtendWith(PactConsumerTestExt.class)
@PactDirectory("pacts")
@PactTestFor(providerName = "승인 API", pactVersion = PactSpecVersion.V4)
class SettlementPactTest {
    // #region pact
    @Pact(consumer = "정산 서비스")
    V4Pact approves(PactDslWithProvider pact) {
        return pact.given("A 지역에 B17이 있다")
                .uponReceiving("정산이 승인을 받아 적는 요청")
                .method("POST").path("/tenants/A/approvals")
                .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
                        "Content-Type", "application/json")
                .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
                .willRespondWith().status(201)
                .body(new PactDslJsonBody()
                        .stringType("bikeId", "B17")
                        .integerType("heldVersion", 8))             // 정수여야 해요
                .toPact(V4Pact.class);
    }
    // #endregion
    @Test void 자전거와_버전을_적는다(MockServer server) throws Exception {
        assertEquals("B17@8", SettlementClient.approve(server.getUrl(), "B17"));
    }
}
