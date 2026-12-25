package ch22.open.rental;

public record Rentals() { public boolean ok(String id) { return ch22.open.common.internal.Rules.ID.matcher(id).matches(); } }
