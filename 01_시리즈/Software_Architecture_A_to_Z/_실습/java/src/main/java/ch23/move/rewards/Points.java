package ch23.move.rewards;

import ch23.move.rental.CloseRental;

public class Points {
    private final CloseRental rentals; public Runnable outage = () -> { };
    public Points(CloseRental rentals) { this.rentals = rentals; }
    public int pay(String id) { outage.run(); return ch23.Policy.points(rentals.closedAt(id).orElseThrow()); }
}
