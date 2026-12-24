package study.ch09;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AnyPortTest {
    // #region port
    HttpServer server;

    @BeforeEach void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);   // 0은 "빈 포트를 골라 줘요"
        server.start();
    }

    @AfterEach void stop() { server.stop(0); }
    // #endregion

    @Test void 상태_확인() { assertTrue(server.getAddress().getPort() > 0); }
    @Test void 요금_조회() { assertTrue(server.getAddress().getPort() > 0); }
}
