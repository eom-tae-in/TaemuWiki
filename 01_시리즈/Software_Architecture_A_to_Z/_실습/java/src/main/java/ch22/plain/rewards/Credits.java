package ch22.plain.rewards;

import ch22.plain.rental.RentalReturned;

public record Credits() { public int post(RentalReturned e) { return 200; } }
