package lab;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 계약 시험: 휴대전화 앱이 기대하는 모양을 따로 적어 두고 견줘요. 이 규칙은 앱 팀과 함께만 고쳐요. */
class MapContractTest {
    static final String EXPECTS =
        "r\\d+ [AB]:B\\d+ (AVAILABLE|RIDING) v\\d+";

    @Test void phoneAppCanRead() {
        var map = new MapController("r1", true, new SimpleMeterRegistry());
        var body = map.map().getBody();
        assertTrue(body.matches(EXPECTS), body);
    }
}
