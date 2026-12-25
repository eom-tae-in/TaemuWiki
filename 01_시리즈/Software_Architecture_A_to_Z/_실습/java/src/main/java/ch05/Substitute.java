package ch05;

import static kit.Kit.*;

import java.sql.Connection;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** 같은 인터페이스를 지켜도 약속은 어길 수 있어요. 세 구현에 같은 시험을 돌려요. */
public class Substitute {
    //#region contract
    /**
     * 대여를 닫아요. 이 글이 약속이에요.
     * - 없는 대여면 NoSuchElementException
     * - 처음 닫은 한 사람에게만 true. 동시에 여럿이 와도 한 명이에요
     */
    interface Rentals { boolean close(String id, Instant at); }
    //#endregion

    //#region naive
    /** 시험용으로 급히 만든 가짜. 컴파일도 되고 혼자 쓰면 멀쩡해요. */
    static class QuickMap implements Rentals {
        final Map<String, Instant> closed = new HashMap<>();
        public boolean close(String id, Instant at) {
            if (closed.get(id) != null) return false;
            nap(5);                                    // 다른 사람이 끼어들 틈
            closed.put(id, at);
            return true;
        }
    }
    //#endregion

    //#region careful
    /** 약속을 지키는 가짜. 있는 대여만 담고, 한 번에 확인하고 바꿔요. */
    static class CarefulMap implements Rentals {
        final Map<String, String> state = new ConcurrentHashMap<>(Map.of("R1", "OPEN"));
        public boolean close(String id, Instant at) {
            if (!state.containsKey(id)) throw new NoSuchElementException(id);
            return state.replace(id, "OPEN", "CLOSED " + at);
        }
    }
    //#endregion

    /** 진짜 저장소. */
    static class Table implements Rentals {
        final String name;
        Table(String name) { this.name = name; sql(h2(name), "CREATE TABLE rental(id VARCHAR(9) PRIMARY KEY, at_ms BIGINT)", "INSERT INTO rental VALUES('R1', NULL)"); }
        public boolean close(String id, Instant at) {
            try (Connection db = h2(name)) {
                if (write(db, "UPDATE rental SET at_ms = ? WHERE id = ? AND at_ms IS NULL", at.toEpochMilli(), id) == 1) return true;
                if (one(db, "SELECT id FROM rental WHERE id = ?", id) == null) throw new NoSuchElementException(id);
                return false;
            } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
        }
    }

    interface Maker { Rentals make(); }
    static final Instant AT = Instant.parse("2026-03-31T14:59:59.999Z");

    public static void main(String[] args) throws Exception {
        int[] w = {22, 16, 18, 20};
        row(w, "구현", "없는 대여", "두 번째로 닫기", "스무 명이 동시에");
        int[] n = {0};
        Object[][] all = {{"DB 표", (Maker) () -> new Table("ch05t" + n[0]++)}, {"급히 만든 가짜", (Maker) QuickMap::new}, {"약속을 지킨 가짜", (Maker) CarefulMap::new}};
        for (var a : all) { var m = (Maker) a[1]; row(w, a[0], missing(m.make()), second(m.make()), race(m.make())); }
    }

    static String missing(Rentals r) { try { return "틀림(" + r.close("R9", AT) + ")"; } catch (NoSuchElementException e) { return "지킴"; } }
    static String second(Rentals r) { return r.close("R1", AT) && !r.close("R1", AT) ? "지킴" : "틀림"; }
    static String race(Rentals r) throws Exception {
        var gate = new CyclicBarrier(20); var won = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) pool.submit(() -> { gate.await(); if (r.close("R1", AT)) won.incrementAndGet(); return null; });
        }
        return won.get() == 1 ? "지킴(1명)" : "틀림(여러 명)";
    }
}
