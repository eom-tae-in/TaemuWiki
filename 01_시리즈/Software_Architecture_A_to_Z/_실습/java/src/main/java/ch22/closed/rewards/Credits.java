package ch22.closed.rewards;

public record Credits() { public boolean ok(String id) { return ch22.closed.common.Ids.ok(id); } }
