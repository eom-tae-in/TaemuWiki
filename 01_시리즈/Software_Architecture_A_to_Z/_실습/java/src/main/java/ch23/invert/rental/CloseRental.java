package ch23.invert.rental;

import java.time.Instant;
import java.util.*;

public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>(); private final PointsOnReceipt points;
    public CloseRental(PointsOnReceipt points) { this.points = points; }
    public String close(String id, Instant at) { closed.put(id, at); return points.forReturn(id, at) + "점"; }
}
