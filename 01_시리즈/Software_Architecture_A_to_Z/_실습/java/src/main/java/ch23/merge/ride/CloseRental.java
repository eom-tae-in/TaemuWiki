package ch23.merge.ride;

import java.time.Instant;
import java.util.*;

public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>(); final Points points = new Points(this);
    public Runnable outage = () -> { };
    public String close(String id, Instant at) { closed.put(id, at); return points.pay(id) + "점"; }
}

class Points {
    private final CloseRental rentals;
    Points(CloseRental rentals) { this.rentals = rentals; }
    int pay(String id) { rentals.outage.run(); return ch23.Policy.points(rentals.closed.get(id)); }
}
