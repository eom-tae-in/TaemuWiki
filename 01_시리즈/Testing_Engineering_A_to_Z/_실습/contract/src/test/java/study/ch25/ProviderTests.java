package study.ch25;

import au.com.dius.pact.provider.junit5.*;
import au.com.dius.pact.provider.junitsupport.*;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

import java.net.InetSocketAddress;

/** 주는 쪽이 모든 소비자의 계약을 하나씩 돌려요. {@code -Dapi=버전을_지움}처럼 API를 바꿔 봐요. */
@Provider("승인 API") @PactFolder("pacts")
class ProviderTests {
    static HttpServer server;

    @BeforeAll static void start() throws Exception {
        byte[] body = Change.now().json.apply(Change.V1).getBytes();
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", e -> {
            e.getResponseHeaders().add("Content-Type", "application/json");
            boolean noPhone = Change.now() == Change.요청에_필수를_더함 && !new String(e.getRequestBody().readAllBytes()).contains("phone");
            e.sendResponseHeaders(noPhone ? 400 : 201, body.length);
            try (var out = e.getResponseBody()) { out.write(body); }
        });
        server.start();
    }
    @AfterAll static void stop() { server.stop(0); }

    // #region verify
    @BeforeEach void target(PactVerificationContext pact) {
        pact.setTarget(new HttpTestTarget("localhost", server.getAddress().getPort()));
    }
    // 진짜 서버라면 여기서 데이터를 만들어요
    @State("A 지역에 B17이 있다") void bikeIsHere() {}

    @TestTemplate @ExtendWith(PactVerificationInvocationContextProvider.class)
    void 소비자의_요청을_그대로_보내_본다(PactVerificationContext pact) {
        pact.verifyInteraction();
    }
    // #endregion
}
