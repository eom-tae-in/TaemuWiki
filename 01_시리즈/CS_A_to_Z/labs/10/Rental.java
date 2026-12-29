import java.util.*;

/** 한 프로세스 안에서만 맞는 대여 승인이에요. 테스트를 배우려고 DB 대신 맵을 써요. */
public class Rental {
    record Result(int status, String approvalId, String code) {}
    record Saved(String bike, Result result) {}

    private final Map<String, String> bikes = new TreeMap<>();              // "A/B17" → 상태
    private final Map<String, Saved> saved = new HashMap<>();               // 멱등 기록
    private final Map<String, String> homeOf;                               // 회원 → 대여할 수 있는 지역
    private final Runnable afterBikeUpdate;                                 // 고장을 끼워 넣는 자리
    private int approvals = 0;

    Rental(Map<String, String> homeOf, Runnable afterBikeUpdate) {
        this.homeOf = homeOf; this.afterBikeUpdate = afterBikeUpdate;
        for (String b : List.of("A/B17", "A/B18", "B/B17")) bikes.put(b, "AVAILABLE");
    }

    synchronized Result approve(String region, String user, String key, String bike) {
        if (!region.equals(homeOf.get(user))) return new Result(403, null, "FORBIDDEN");
        String scope = region + "/" + user + "/" + key, target = region + "/" + bike;
        Saved before = saved.get(scope);
        if (before != null) {
            if (!before.bike().equals(bike)) return new Result(409, null, "KEY_REUSED");
            return before.result();
        }
        if (!"AVAILABLE".equals(bikes.get(target))) return new Result(409, null, "BIKE_UNAVAILABLE");
        bikes.put(target, "HELD");
        try {
            afterBikeUpdate.run();
        } catch (RuntimeException e) {
            bikes.put(target, "AVAILABLE");
            throw e;
        }
        Result ok = new Result(201, "R" + ++approvals, null);
        saved.put(scope, new Saved(bike, ok));
        return ok;
    }

    synchronized String state(String target) { return bikes.get(target); }
    synchronized int approvals() { return approvals; }
}
