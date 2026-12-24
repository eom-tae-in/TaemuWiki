package quality.ch35.steady;

import org.junit.jupiter.api.*;

import java.net.ServerSocket;

import static org.junit.jupiter.api.Assertions.*;

class BNeighborTests {
    @Test void 사_옆에서도_빈_포트를_받는다() throws Exception {
        try (var server = new ServerSocket(0)) { Thread.sleep(50); assertTrue(server.isBound()); }
    }
}
