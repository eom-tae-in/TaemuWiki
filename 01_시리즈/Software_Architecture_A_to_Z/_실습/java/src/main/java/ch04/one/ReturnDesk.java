package ch04.one;

import java.time.Instant;
import java.util.Map;

/** 세 사람의 부탁이 한 클래스에 모여 있어요. */
public class ReturnDesk {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public String close(String rental, String station, Instant at,
                        Map<String, Instant> closed, Map<String, Integer> ledger) {
        if (station == null) throw new IllegalArgumentException("대여소를 몰라요");
        if (closed.putIfAbsent(rental, at) != null) return "이미 반납했어요";
        int points = at.isBefore(CUT) ? 200 : 300;
        ledger.put(rental, points);
        return "반납했어요. " + points + "점이 쌓여요";
    }
}
