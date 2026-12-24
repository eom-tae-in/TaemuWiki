package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/** 100건을 한꺼번에 보내는 세 가지 부하. 먼저 결과가 맞는지 보고, 그다음에 시간을 봐요. */
class ThreeLoads {
    static final int N = 100, RUNS = 5;
    record Shot(String rider, String key, String bike) { }
    static final Map<String, IntFunctionOfShot> LOADS = new LinkedHashMap<>();
    interface IntFunctionOfShot { Shot of(int i); }
    static {
        // #region loads
        LOADS.put("한 대에 100명", i -> new Shot("P" + i, "k" + i, "B17"));
        LOADS.put("같은 요청 100번", i -> new Shot("P1", "k1", "B17"));
        LOADS.put("저마다 다른 자전거", i -> new Shot("P" + i, "k" + i, "N" + i));
        // #endregion
    }
    static final Map<String, String> NAMES = new LinkedHashMap<>();
    static { NAMES.put("conditional", "조건부 UPDATE"); NAMES.put("version", "@Version"); NAMES.put("locking", "먼저 잠금"); }

    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (var a : NAMES.entrySet()) for (int servers = 1; servers <= 2; servers++) {
                var pods = new ArrayList<Pod>(); try {
                    for (int i = 0; i < servers; i++) pods.add(new Pod(db.name, "--moduta.approver=" + a.getKey(), "--moduta.extra-riders=" + N));
                    db.run("command.sql"); for (int warm = 0; warm < 3; warm++) for (var l : LOADS.values()) { reset(db); fire(pods, l, new Times(), new ConcurrentHashMap<>(), new AtomicInteger()); }
                    say("%s, 서버 %d대", a.getValue(), servers);
                    for (var l : LOADS.entrySet()) {
                        var times = new Times(); var said = new ConcurrentHashMap<String, AtomicInteger>(); var tries = new AtomicInteger(); var approvals = new TreeSet<Integer>(); var p95 = new ArrayList<Double>(); double took = 0;
                        for (int run = 0; run < RUNS; run++) { reset(db); ids.clear(); var one = new Times(); took += fire(pods, l.getValue(), one, said, tries); times.all.addAll(one.all); p95.add(one.ms(95)); approvals.add(db.count("approval")); check(db, l.getKey()); if (l.getKey().startsWith("같은")) must(ids.size() == 1, "승인 ID " + ids); }
                        int want = l.getKey().startsWith("저마다") ? N : 1; must(approvals.equals(Set.of(want)), l.getKey() + " 승인 " + approvals);
                        say("  %s: 승인 %d건씩, 답 %s, 보낸 횟수 %d", l.getKey(), want, new TreeMap<>(said), tries.get());
                        say("    p50 %.0f, p95 %.0f(회차별 %.0f~%.0f), p99 %.0f, 최대 %.0fms, 표본 %d개. 1초에 요청 %.0f건, 승인 %.0f건", times.ms(50), times.ms(95), Collections.min(p95), Collections.max(p95), times.ms(99), times.ms(100), times.all.size(), RUNS * N / took, RUNS * want / took);
                    }
                } finally { for (var p : pods) p.close(); }
            }
        });
    }
    static final Set<String> ids = ConcurrentHashMap.newKeySet();
    static void reset(Db db) throws Exception { db.run("schema.sql"); db.jdbc.sql("INSERT INTO bike VALUES " + IntStream.rangeClosed(1, N).mapToObj(i -> "('A', 'N" + i + "', 'AVAILABLE', 7)").collect(Collectors.joining(", "))).update(); }

    // #region right
    /** 빠르기를 보기 전에 결과부터 맞는지 봐요. */
    static void check(Db db, String load) {
        String wrong = """
                SELECT COUNT(*) FROM bike b WHERE b.tenant_id = 'A' AND
                  (SELECT COUNT(*) FROM approval a
                   WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id)
                  <> CASE WHEN b.bike_state = 'HELD' AND b.version_no = 8
                          THEN 1 ELSE 0 END
                """;
        must(db.jdbc.sql(wrong).query(Integer.class).single() == 0, load);
    }
    // #endregion

    /** 100명이 함께 출발해요. 다시 하라는 답이면 같은 키로 다시 보내고, 시간은 처음 누른 때부터 재요. */
    static double fire(List<Pod> pods, IntFunctionOfShot load, Times times, Map<String, AtomicInteger> said, AtomicInteger tries) throws Exception {
        var go = new CountDownLatch(1); var all = new ArrayList<Future<?>>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= N; i++) { var s = load.of(i); var pod = pods.get(i % pods.size()); all.add(pool.submit(() -> {
                go.await(); long start = System.nanoTime(); Service.Answer a; int n = 0;
                do { if (n > 0) Thread.sleep(ThreadLocalRandom.current().nextLong(50)); a = pod.post(s.rider(), s.key(), s.bike()); tries.incrementAndGet(); } while ((a.status() == 503 || a.status() == 0) && ++n < 20);
                times.add(System.nanoTime() - start); if (a.status() == 201) ids.add(a.id()); said.computeIfAbsent(a.status() + (a.status() == 201 || a.status() == 200 ? "" : " " + a.code()), k -> new AtomicInteger()).incrementAndGet(); return null; })); }
            long begin = System.nanoTime(); go.countDown(); for (var f : all) f.get(); return (System.nanoTime() - begin) / 1e9;
        }
    }
}
