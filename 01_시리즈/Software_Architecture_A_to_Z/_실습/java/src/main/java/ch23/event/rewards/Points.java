package ch23.event.rewards;

import ch23.event.rental.RentalReturned;
import java.util.*;
import org.springframework.context.event.EventListener;

//#region listen
public class Points {
    public Runnable outage = () -> { };
    public final Map<String, Integer> paid = new HashMap<>();
    public String thread;

    @EventListener
    void on(RentalReturned e) {
        thread = Thread.currentThread().getName();
        outage.run();
        paid.put(e.rentalId(), ch23.Policy.points(e.at()));
    }
}
//#endregion
