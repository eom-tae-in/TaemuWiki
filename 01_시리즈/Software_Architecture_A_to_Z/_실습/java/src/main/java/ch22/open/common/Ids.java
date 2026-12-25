package ch22.open.common;

public final class Ids { private Ids() { } public static boolean ok(String id) { return ch22.open.common.internal.Rules.ID.matcher(id).matches(); } }
