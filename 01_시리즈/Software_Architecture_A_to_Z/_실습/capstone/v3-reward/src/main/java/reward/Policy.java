package reward;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public record Policy(@Value("${policy.v2-from}") Instant v2From) {
    public record Quote(String policy, int points) { }
    public Quote quote(Instant returnedAt) { return returnedAt.isBefore(v2From) ? new Quote("v1", 200) : new Quote("v2", 300); }
}
