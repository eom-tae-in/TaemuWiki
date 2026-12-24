package ch40;

import lab.*;

import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 연습문제 40. 앱 p99는 50ms인데 서버 기록은 깨끗해요. 무엇을 바꾸면 빨라지나요? */
public class PoolQuiz {
    // #region quiz
    static long[] visit(BlockingQueue<Raw> pool, boolean callInside) throws Exception {
        long t0 = System.nanoTime();
        Raw link = pool.take();
        long t1 = System.nanoTime();
        try {
            link.ask("GET", "lab05:x");
            if (callInside) otherService();       // 연결을 쥔 채 다른 서비스를 불러요
        } finally { pool.add(link); }
        if (!callInside) otherService();
        return new long[]{t1 - t0, System.nanoTime() - t0};
    }
    static void otherService() { pause(10); }
    // #endregion
    static void run(Lab lab, String title, int links, boolean inside) throws Exception {
        var pool = new ArrayBlockingQueue<Raw>(links); for (int i = 0; i < links; i++) pool.add(new Raw(lab.port));
        lab.cli("CONFIG", "RESETSTAT"); lab.cli("SLOWLOG", "RESET");
        var all = new ConcurrentLinkedQueue<long[]>(); long end = System.nanoTime() + 3_000_000_000L;
        try (var twenty = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) twenty.submit(() -> { while (System.nanoTime() < end) { all.add(visit(pool, inside)); pause(20); } return 0; });
        }
        var m = java.util.regex.Pattern.compile("cmdstat_get:calls=(\\d+),usec=\\d+,usec_per_call=([\\d.]+)").matcher(lab.cli("INFO", "commandstats")); check(m.find(), "GET 통계");
        if (title != null) say("%1$s%n   전체 p99 %2$.1fms, 연결 기다림 p99 %3$.1fms, 처리한 요청 %6$,d개%n   서버의 GET %4$.1f마이크로초, SLOWLOG %5$s건", title,
                Times.at(99, all.stream().mapToLong(x -> x[1]).toArray()), Times.at(99, all.stream().mapToLong(x -> x[0]).toArray()),
                Double.parseDouble(m.group(2)), lab.cli("SLOWLOG", "LEN"), all.size());
        for (var r : pool) r.close();
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            lab.cmd().set("lab05:x", "12"); run(lab, null, 4, true);
            run(lab, "지금 (연결 4개)", 4, true);
            run(lab, "연결을 16개로", 16, true);
            run(lab, "연결 4개, 쥐는 시간을 짧게", 4, false);
        }
    }
}
