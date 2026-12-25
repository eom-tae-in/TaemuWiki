package ch22.closed.rental;

public record Rentals() { public boolean ok(String id) { return ch22.closed.common.internal.Rules.ID.matcher(id).matches(); } }
