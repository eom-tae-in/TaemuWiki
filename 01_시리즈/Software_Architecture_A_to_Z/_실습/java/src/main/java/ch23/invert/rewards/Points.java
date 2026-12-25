package ch23.invert.rewards;

import java.time.Instant;

public class Points implements ch23.invert.rental.PointsOnReceipt {
    public Runnable outage = () -> { };
    public int forReturn(String rentalId, Instant at) { outage.run(); return ch23.Policy.points(at); }
}
