package ride.lab;

import java.time.*;
import org.springframework.stereotype.Component;

/** 실습에서 시각을 바꿀 수 있는 시계. 진짜 앱에서는 InstantSource.system()을 써요. */
@Component
class LabClock implements InstantSource {
    static final Instant START = Instant.parse("2026-03-31T14:00:00Z");
    private volatile Instant now = START;
    @Override public Instant instant() { return now; }
    void set(Instant at) { now = at; }
}
