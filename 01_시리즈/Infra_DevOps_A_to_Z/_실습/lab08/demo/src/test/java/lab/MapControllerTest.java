package lab;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapControllerTest {
    @Test void showsBike() {
        var meters = new SimpleMeterRegistry();
        var result = new MapController("r1", true, meters).map();
        assertEquals(200, result.getStatusCode().value());
        assertEquals("r1 A:B17 AVAILABLE v7", result.getBody());
        assertEquals(1.0, meters.get("lab.map.requests").tag("outcome", "ok").counter().count());
    }

    @Test void reportsUnavailable() {
        var meters = new SimpleMeterRegistry();
        var result = new MapController("r2", false, meters).map();
        assertEquals(503, result.getStatusCode().value());
        assertEquals("r2 MAP_UNAVAILABLE", result.getBody());
        assertEquals(1.0, meters.get("lab.map.requests").tag("outcome", "failed").counter().count());
    }
}
