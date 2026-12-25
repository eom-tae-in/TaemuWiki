package ch22.named.rewards;

import ch22.named.rental.events.RentalReturned;

public record Credits() { public int post(RentalReturned e) { return 200; } }
