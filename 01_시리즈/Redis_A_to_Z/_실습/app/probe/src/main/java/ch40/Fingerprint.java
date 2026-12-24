package ch40;

import lab.*;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

import static lab.Lab.*;

/** 느리게 만드는 원인을 하나씩 넣고, 요청 안의 단계별 시간과 서버 기록을 나란히 봐요. */
public class Fingerprint {
    static final String KEY = "lab05:{A:S1}:info", BIG = "lab05:{A}:map";
    static final JsonMapper json = new JsonMapper();

    // #region trace
    record Trace(long queue, long trip, long read) { }           // 연결 기다림, 오가기, 글자 풀기

    static Trace once(BlockingQueue<Raw> pool, String key, long holdMs)
            throws Exception {
        long t0 = System.nanoTime();
        Raw link = pool.take();                                 // 빌릴 연결이 없으면 여기서 기다려요
        long t1 = System.nanoTime(), t2;
        String text;
        try {
            text = link.ask("GET", key); t2 = System.nanoTime();
            if (holdMs > 0) pause(holdMs);                      // 연결을 쥔 채 다른 일을 하는 코드
        } finally { pool.add(link); }
        long t3 = System.nanoTime();
        json.readTree(text);
        return new Trace(t1 - t0, t2 - t1, System.nanoTime() - t3);
    }
    // #endregion

    static double p99(List<Trace> all, ToLongFunction<Trace> f) { return Times.at(99, all.stream().mapToLong(f).toArray()); }

    static void run(Lab lab, String title, int port, int links, String key, long holdMs, Runnable beside) throws Exception {
        var pool = new ArrayBlockingQueue<Raw>(links); for (int i = 0; i < links; i++) pool.add(new Raw(port));
        var all = new ConcurrentLinkedQueue<Trace>();
        for (int round = 0; round < 2; round++) {                // 첫 판은 몸풀기
            all.clear(); lab.cli("CONFIG", "RESETSTAT"); lab.cli("SLOWLOG", "RESET");
            long end = System.nanoTime() + 2_500_000_000L; var stop = new java.util.concurrent.atomic.AtomicBoolean();
            var side = Thread.ofPlatform().start(() -> { while (!stop.get()) { beside.run(); pause(200); } });
            try (var ten = Executors.newFixedThreadPool(10)) {
                for (int i = 0; i < 10; i++) ten.submit(() -> { while (System.nanoTime() < end) { all.add(once(pool, key, holdMs)); pause(5); } return 0; });
            }
            stop.set(true); side.join();
        }
        var m = java.util.regex.Pattern.compile("cmdstat_get:calls=\\d+,usec=\\d+,usec_per_call=([\\d.]+)").matcher(lab.cli("INFO", "commandstats"));
        check(m.find(), "GET 통계");
        var slow = new TreeSet<String>(); for (Object o : lab.cmd().slowlogGet(128)) slow.add(String.valueOf(((List<?>) ((List<?>) o).get(3)).getFirst()));
        var list = List.copyOf(all);
        say("%s %8.1f %12.1f %9.1f %10.1f %12.0f   %s", pad(title, 14), p99(list, t -> t.queue + t.trip + t.read), p99(list, Trace::queue), p99(list, Trace::trip), p99(list, Trace::read),
                Double.parseDouble(m.group(1)), slow.isEmpty() ? "없음" : String.join(",", slow));
        for (var r : pool) r.close();
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var far = new Relay(lab.port, 0); var side = new Raw(lab.port)) {
            var redis = lab.cmd(); redis.set(KEY, "{\"name\":\"A역\",\"bikes\":12}");
            var b = new StringBuilder("["); for (int i = 0; i < 40_000; i++) b.append(i > 0 ? "," : "").append("{\"id\":\"S").append(i).append("\",\"bikes\":").append(i % 30).append(",\"lat\":37.5,\"lon\":127.0}");
            redis.set(BIG, b.append("]").toString());
            lab.cli("EVAL", "for i = 1, 300000 do redis.call('HSET', 'lab05:rides:all', i, 'B' .. (i % 500)) end", "0");
            Runnable nothing = () -> { };
            say("요청 100개 중 99번째로 느린 시간(ms), 서버의 GET은 평균(마이크로초)");
            say("넣은 원인          전체  연결 기다림    오가기  글자 풀기   서버의 GET   SLOWLOG");
            run(lab, "없음", lab.port, 10, KEY, 0, nothing);
            run(lab, "옆의 느린 명령", lab.port, 10, KEY, 0, () -> { try { side.ask("HGETALL", "lab05:rides:all"); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); } });
            far.delay(8_000); run(lab, "먼 길", far.port(), 10, KEY, 0, nothing);
            run(lab, "모자란 연결", lab.port, 2, KEY, 5, nothing);
            run(lab, "큰 값", lab.port, 10, BIG, 0, nothing);
        }
    }
}
