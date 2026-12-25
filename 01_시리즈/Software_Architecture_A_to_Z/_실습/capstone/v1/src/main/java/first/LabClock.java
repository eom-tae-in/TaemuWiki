package first;

import java.time.*;
import org.springframework.stereotype.Component;

/** 실습에서 시각을 바꿀 수 있는 시계. */
@Component
class LabClock {
    private volatile Instant now = Instant.parse("2026-03-31T14:00:00Z");
    Instant now() { return now; }
    void set(Instant at) { now = at; }
}
