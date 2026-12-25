package ch23.event.rental;

public record RentalReturned(String rentalId, java.time.Instant at) { }
