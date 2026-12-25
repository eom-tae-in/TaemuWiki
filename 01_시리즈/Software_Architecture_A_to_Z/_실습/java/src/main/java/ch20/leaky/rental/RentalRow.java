package ch20.leaky.rental;

public record RentalRow(String id, String bike, java.time.Instant returnedAt) { }
