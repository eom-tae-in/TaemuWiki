package reward;

import java.time.Instant;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public record Policy(@Value("${policy.v2-from}") Instant v2From, @Value("${policy.v3-from}") Instant v3From, @Value("${policy.v3-stations}") Set<String> designated) {
    enum Status { PAID, NOT_ELIGIBLE, NEEDS_STATION }
    public record Decision(Status status, String policy, int points) { }

    public Decision decide(Returned e) {
        if (e.returnedAt().isBefore(v2From)) return new Decision(Status.PAID, "v1", 200);
        if (e.returnedAt().isBefore(v3From)) return new Decision(Status.PAID, "v2", 350);
        if (e.station() == null) return new Decision(Status.NEEDS_STATION, "v3", 0);
        return designated.contains(e.tenant() + "/" + e.station()) ? new Decision(Status.PAID, "v3", 350) : new Decision(Status.NOT_ELIGIBLE, "v3", 0);
    }
}
