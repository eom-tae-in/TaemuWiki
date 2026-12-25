package ch59;

import static kit.Kit.*;

import java.util.*;
import java.util.concurrent.*;
import kit.Ride;

/** 전달기의 손잡이 둘(주기, 한 번에 가져오는 수)을 하나씩 돌리며 지급 지연과 DB에 물은 횟수를 재요. */
public class Sensitive {
    static final int[] W = {30, 16, 16, 14};
    record Seen(double middle, double worst, int asked, double drained) { }

    //#region relay
    /** 주기마다 깨서, 안 보낸 것을 정한 수만큼 가져와 보내요. */
    static int relay(Ride ride, int every, int batch, int until,
            Map<String, Long> done) throws Exception {
        int asked = 0;
        while (done.size() < until) {
            Thread.sleep(every);
            asked++;
            var some = ride.rental.queryForList("""
                    SELECT event_id FROM outbox WHERE NOT delivered
                    ORDER BY event_id LIMIT ?""", String.class, batch);
            for (var event : some) {
                ride.relay.deliver("A", event);
                done.put(event, System.nanoTime());
            }
        }
        return asked;
    }
    //#endregion
    static void bikes(Ride ride, int n) {
        ride.reset();
        for (int i = 0; i < n; i++) ride.rental.update("INSERT INTO rental(tenant,rental_id,rider,bike) VALUES('A',?,'U1','B17')", "N" + i);
    }
    static void back(Ride ride, int i, Map<String, Long> at) { var e = "E%04d".formatted(i); ride.returns.close("A", "N" + i, e, Ride.BEFORE); at.put(e, System.nanoTime()); }

    /** 40ms마다 한 건씩 100건이 돌아오는 보통 날. */
    static Seen normal(Ride ride, int every, int batch) throws Exception {
        int n = 100; bikes(ride, n);
        Map<String, Long> at = new ConcurrentHashMap<>(), done = new ConcurrentHashMap<>();
        var one = Executors.newSingleThreadExecutor();
        var asked = one.submit(() -> relay(ride, every, batch, n, done));
        for (int i = 0; i < n; i++) { back(ride, i, at); Thread.sleep(40); }
        int count = asked.get(); one.shutdown();
        var late = at.keySet().stream().map(e -> (done.get(e) - at.get(e)) / 1e6).sorted().toList();
        return new Seen(late.get(n / 2), late.get(n - 1), count, 0);
    }
    /** 보상이 멈춘 동안 300건이 밀렸다가 다시 켜진 때. */
    static Seen recovery(Ride ride, int every, int batch) throws Exception {
        int n = 300; bikes(ride, n);
        Map<String, Long> at = new HashMap<>(), done = new HashMap<>();
        for (int i = 0; i < n; i++) back(ride, i, at);
        long start = System.nanoTime(); int count = relay(ride, every, batch, n, done);
        return new Seen(0, 0, count, (System.nanoTime() - start) / 1e9);
    }
    public static void main(String[] args) throws Exception {
        try (var ride = new Ride()) {
            normal(ride, 50, 100);
            say("[보통 날: 40ms마다 한 건]");
            row(W, "주기, 한 번에", "지연 가운데 값", "가장 늦은 것", "DB에 물은 수");
            for (int[] k : new int[][]{{50, 100}, {200, 100}, {1000, 100}, {200, 10}}) { var s = normal(ride, k[0], k[1]); row(W, k[0] + "ms, " + k[1] + "건", "%.0fms".formatted(s.middle), "%.0fms".formatted(s.worst), s.asked + "번"); }
            say("");
            say("[밀린 300건을 비우는 때]");
            row(W, "주기, 한 번에", "다 비운 때", "", "DB에 물은 수");
            for (int[] k : new int[][]{{200, 100}, {200, 10}}) { var s = recovery(ride, k[0], k[1]); row(W, k[0] + "ms, " + k[1] + "건", "%.1f초".formatted(s.drained), "", s.asked + "번"); }
        }
    }
}
