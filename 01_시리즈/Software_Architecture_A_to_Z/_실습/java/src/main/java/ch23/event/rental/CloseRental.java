package ch23.event.rental;

import java.time.Instant;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;

//#region publish
public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>();
    private final ApplicationEventPublisher events;
    public CloseRental(ApplicationEventPublisher e) { events = e; }

    public String close(String id, Instant at) {
        closed.put(id, at);
        events.publishEvent(new RentalReturned(id, at));   // 누가 듣는지 몰라요
        return "적립 예정";
    }
}
//#endregion
