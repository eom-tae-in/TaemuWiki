package bike.ch25;

import au.com.dius.pact.provider.junit5.*;
import au.com.dius.pact.provider.junitsupport.*;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import bike.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 소비자들의 계약을 진짜 승인 API로 검증해요. */
@Provider("승인 API") @PactFolder("../contract/pacts")
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @Import(MySqlConfig.class)
class RealApiPactTests {
    @LocalServerPort int port;
    @Autowired JdbcClient jdbc;

    // #region state
    @State("A 지역에 B17이 있다")
    void bikeIsHere() { Seed.reset(jdbc); }             // 계약이 말한 처음 상태를 진짜로 만들어요
    // #endregion

    @BeforeEach void target(PactVerificationContext pact) { pact.setTarget(new HttpTestTarget("localhost", port)); }

    @TestTemplate @ExtendWith(PactVerificationInvocationContextProvider.class)
    void 소비자의_요청을_그대로_보내_본다(PactVerificationContext pact) { pact.verifyInteraction(); }
}
