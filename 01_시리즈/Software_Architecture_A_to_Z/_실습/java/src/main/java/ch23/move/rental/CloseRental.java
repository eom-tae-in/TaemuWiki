package ch23.move.rental;

import java.time.Instant;
import java.util.*;

/** 반납만 답해요. 포인트는 보상 화면이 보여 줘요. */
public class CloseRental {
    private final Map<String, Instant> closed = new HashMap<>();
    public String close(String id, Instant at) { closed.put(id, at); return "포인트 칸 없음"; }
    public Optional<Instant> closedAt(String id) { return Optional.ofNullable(closed.get(id)); }
}
