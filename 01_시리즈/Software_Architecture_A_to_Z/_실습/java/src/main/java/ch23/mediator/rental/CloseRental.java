package ch23.mediator.rental;

import java.time.Instant;
import java.util.*;

public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>();
    public Instant close(String id, Instant at) { closed.put(id, at); return at; }
}
