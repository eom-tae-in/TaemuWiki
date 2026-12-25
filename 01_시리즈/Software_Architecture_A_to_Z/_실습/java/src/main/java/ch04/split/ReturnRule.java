package ch04.split;

import java.time.Instant;
import java.util.Map;

/** 대여 운영이 바꾸는 것: 어떤 반납을 받아 주나. */
public class ReturnRule {
    /** 처음 받은 반납이면 true. */
    public boolean accept(String rental, String station, Instant at, Map<String, Instant> closed) {
        if (station == null) throw new IllegalArgumentException("대여소를 몰라요");
        return closed.putIfAbsent(rental, at) == null;
    }
}
