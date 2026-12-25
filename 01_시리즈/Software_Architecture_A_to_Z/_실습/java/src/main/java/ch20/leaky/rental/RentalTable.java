package ch20.leaky.rental;

class RentalTable implements Rentals {
    public RentalRow find(String id) { return new RentalRow(id, "B17", java.time.Instant.parse("2026-03-31T14:59:59.999Z")); }
}
