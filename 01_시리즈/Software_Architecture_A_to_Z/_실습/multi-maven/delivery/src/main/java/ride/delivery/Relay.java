package ride.delivery;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ride.rental.PendingReturns;
import ride.rewards.Credits;

@Component
public record Relay(PendingReturns pending, Credits credits) {
    public Optional<Credits.Result> deliver(String tenant, String eventId) {
        return pending.find(tenant, eventId).map(event -> {
            var result = credits.post(event);
            pending.acknowledge(tenant, eventId);
            return result;
        });
    }
}
