package ch22.named.rental.events;

public record RentalReturned(String rentalId, java.time.Instant at) { }
