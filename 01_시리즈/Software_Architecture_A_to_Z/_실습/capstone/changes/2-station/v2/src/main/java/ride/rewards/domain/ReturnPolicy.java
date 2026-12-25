package ride.rewards.domain;

import java.time.Instant;
import java.util.Set;

public final class ReturnPolicy {
    private static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"),
            MAY = Instant.parse("2026-04-30T15:00:00Z");      // 한국 시각 5월 1일 0시
    /** 대여소 번호도 지역 안에서만 뜻이 있어요. */
    private static final Set<String> DESIGNATED = Set.of("A/S1", "B/S1");

    public sealed interface Decision { String version(); }
    public record Pay(String version, int points) implements Decision { }
    public record NotEligible(String version) implements Decision { }
    public record NeedsStation(String version) implements Decision { }

    //#region decide
    public Decision decide(String tenant, Instant returnedAt, String station) {
        if (returnedAt.isBefore(CUT)) return new Pay("v1", 200);
        if (returnedAt.isBefore(MAY)) return new Pay("v2", 350);
        if (station == null) return new NeedsStation("v3");   // 지어내지 않아요
        return DESIGNATED.contains(tenant + "/" + station)
                ? new Pay("v3", 350) : new NotEligible("v3");
    }
    //#endregion
}
