package kinds;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import ride.rental.RentalReturned;
import ride.rewards.application.RewardBook;
import ride.rewards.domain.ReturnPolicy.Quote;

/** 시험에서 DB 대신 쓰는 가짜 장부. 진짜와 같은 규격 시험을 통과해야 믿을 수 있어요. */
public class MemoryBook implements RewardBook {
    final Map<String, Fact> seen = new HashMap<>(), paid = new HashMap<>(); public final Map<String, Integer> points = new HashMap<>();
    static Fact fact(RentalReturned e) { return new Fact(e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli()); }
    @Override public Optional<Fact> seen(String tenant, String eventId) { return Optional.ofNullable(seen.get(tenant + "/" + eventId)); }
    @Override public Optional<Fact> paid(String tenant, String rentalId) { return Optional.ofNullable(paid.get(tenant + "/" + rentalId)); }
    @Override public void remember(RentalReturned e) { if (seen.putIfAbsent(e.tenant() + "/" + e.eventId(), fact(e)) != null) throw new DuplicateKeyException("inbox"); }
    @Override public void grant(RentalReturned e, Quote quote) { if (paid.putIfAbsent(e.tenant() + "/" + e.rentalId(), fact(e)) != null) throw new DuplicateKeyException("ledger"); points.merge(e.tenant() + "/" + e.rider(), quote.points(), Integer::sum); }
}
