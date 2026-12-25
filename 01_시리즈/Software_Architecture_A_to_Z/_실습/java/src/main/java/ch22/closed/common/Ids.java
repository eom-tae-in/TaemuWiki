package ch22.closed.common;

public final class Ids { private Ids() { } public static boolean ok(String id) { return ch22.closed.common.internal.Rules.ID.matcher(id).matches(); } }
