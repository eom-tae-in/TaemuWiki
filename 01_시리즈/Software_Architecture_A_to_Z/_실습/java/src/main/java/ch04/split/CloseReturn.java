package ch04.split;

import java.time.Instant;
import java.util.Map;

/** 반납 한 번의 차례. 규칙은 모르고 누구에게 물을지만 알아요. */
public class CloseReturn {
    private final ReturnRule rule = new ReturnRule();
    private final ReturnPoints points = new ReturnPoints();
    private final ReturnNotice notice = new ReturnNotice();

    public String close(String rental, String station, Instant at,
                        Map<String, Instant> closed, Map<String, Integer> ledger) {
        if (!rule.accept(rental, station, at, closed)) return notice.again();
        int earned = points.of(at);
        ledger.put(rental, earned);
        return notice.of(earned);
    }
}
