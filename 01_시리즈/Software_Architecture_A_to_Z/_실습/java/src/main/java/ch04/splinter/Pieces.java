package ch04.splinter;

import java.time.Instant;
import java.util.Map;

/** 줄마다 클래스 하나. 무엇과 무엇이 함께여야 하는지는 어디에도 적혀 있지 않아요. */
public class Pieces {
    public static class DuplicateChecker {
        public boolean closedAlready(String rental, Map<String, Instant> closed) { return closed.containsKey(rental); }
    }
    public static class ReturnTimeKeeper {
        public void keep(String rental, Instant at, Map<String, Instant> closed) { closed.put(rental, at); }
    }
    public static class PointFinder {
        public int find(Instant at) { return at.isBefore(Instant.parse("2026-03-31T15:00:00Z")) ? 200 : 300; }
    }
    public static class LedgerAdder {
        public void add(String rental, int points, Map<String, Integer> ledger) { ledger.merge(rental, points, Integer::sum); }
    }
}
