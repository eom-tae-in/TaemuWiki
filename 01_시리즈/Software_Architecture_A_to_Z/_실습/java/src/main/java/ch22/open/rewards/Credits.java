package ch22.open.rewards;

public record Credits() { public boolean ok(String id) { return ch22.open.common.Ids.ok(id); } }
