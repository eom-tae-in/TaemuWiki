package rental.internal;

import java.util.*;

/** 승인 모듈의 속사정이에요. 내일 바뀔 수 있어요. */
public class Table implements rental.api.Rentals {
    public final List<Held> rows = new ArrayList<>(List.of(new Held("A", "B17", "R1")));
    public int heldCount(String region) { return (int) rows.stream().filter(h -> h.region().equals(region)).count(); }
}
