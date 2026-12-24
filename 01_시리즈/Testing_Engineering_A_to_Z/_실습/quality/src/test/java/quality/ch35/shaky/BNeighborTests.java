package quality.ch35.shaky;

import org.junit.jupiter.api.*;

import java.net.ServerSocket;

import static org.junit.jupiter.api.Assertions.*;

/** 같은 포트를 쓰는 옆 테스트예요. */
class BNeighborTests {
    @Test void 사_옆에서도_같은_포트를_연다() throws Exception {
        try (var server = new ServerSocket(18_099)) { Thread.sleep(50); assertTrue(server.isBound()); }
    }
}
