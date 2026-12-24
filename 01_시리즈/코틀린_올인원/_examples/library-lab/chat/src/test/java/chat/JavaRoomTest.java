package chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;

// region java-test
class JavaRoomTest {
    private final Instant noon = Instant.parse("2026-12-25T12:00:00Z");

    @Test
    void readsNaturallyFromJava() {
        assertEquals("3분", JavaRoom.badge(noon.minusSeconds(180), noon));
        assertEquals("방금 전", JavaRoom.badge(noon.minusSeconds(20), noon));
    }
}
// endregion
