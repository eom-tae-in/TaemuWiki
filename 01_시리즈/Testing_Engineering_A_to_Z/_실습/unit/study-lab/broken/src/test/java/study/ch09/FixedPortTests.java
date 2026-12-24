package study.ch09;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 서버를 끄지 않은 테스트는 통과하고, 그다음 테스트가 실패해요. */
@TestMethodOrder(MethodOrderer.MethodName.class)
class FixedPortTests {
    // #region port
    HttpServer server;

    @BeforeEach void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 18080), 0);
        server.start();
    }                                                           // @AfterEach에서 끄는 것을 잊었어요

    @Test void a_상태_확인() { assertTrue(server.getAddress().getPort() > 0); }
    @Test void b_요금_조회() { assertTrue(server.getAddress().getPort() > 0); }
    // #endregion
}
