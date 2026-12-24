package ch40;

import lab.*;

import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 1ms마다 한 명씩 와서 GET을 해요. 그 옆에서 보고서 작업이 0.5초마다 큰 Hash를 통째로 읽어요. */
public class SlowOnes {
    static final String KEY = "lab05:{A:S1}:bikes"; static final int PEOPLE = 5_000;

    static long[] visit(Lab lab, boolean report) throws Exception {
        var link = lab.connect(); link.async().get(KEY).get();
        var stop = new java.util.concurrent.atomic.AtomicBoolean();
        var job = Thread.ofPlatform().start(() -> {
            try (var other = new Raw(lab.port)) {
                other.ask("CLIENT", "SETNAME", "night-report");
                while (!stop.get()) { if (report) other.ask("HGETALL", "lab05:rides:all"); pause(500); }
            } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        long[] took = new long[PEOPLE]; var done = new CountDownLatch(PEOPLE);
        long start = System.nanoTime();
        for (int i = 0; i < PEOPLE; i++) {
            int me = i; long due = start + i * 1_000_000L;                       // 이 사람이 오기로 한 시각
            for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, 100_000); else Thread.onSpinWait();
            link.async().get(KEY).whenComplete((v, e) -> { took[me] = System.nanoTime() - due; done.countDown(); });
        }
        done.await(); stop.set(true); job.join(); link.close();
        return took;
    }
    static void tell(String title, long[] ns) {
        say("%s  평균 %5.2fms   50번째 %5.2fms   95번째 %6.2fms   99번째 %6.2fms   꼴찌 %6.2fms", pad(title, 14),
                Times.average(ns), Times.at(50, ns), Times.at(95, ns), Times.at(99, ns), Times.at(100, ns));
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd(); redis.set(KEY, "12");
            lab.cli("EVAL", "for i = 1, 300000 do redis.call('HSET', 'lab05:rides:all', i, 'B' .. (i % 500)) end", "0");
            visit(lab, false);                                                        // 몸풀기
            say("5,000명을 빠른 순서로 세워 100명으로 줄였을 때");
            tell("보고서 없음", visit(lab, false));
            lab.cli("CONFIG", "RESETSTAT"); lab.cli("SLOWLOG", "RESET");
            long[] ns = visit(lab, true);
            tell("보고서와 함께", ns);
            say("");
            var m = java.util.regex.Pattern.compile("cmdstat_get:calls=(\\d+),usec=\\d+,usec_per_call=([\\d.]+)").matcher(lab.cli("INFO", "commandstats"));
            check(m.find(), "GET 통계");
            say("서버가 본 GET: %,d번, 한 번에 평균 %s마이크로초", Integer.parseInt(m.group(1)), m.group(2));
            var names = new TreeMap<String, Integer>();
            for (Object o : redis.slowlogGet(128)) names.merge(String.valueOf(((List<?>) ((List<?>) o).get(3)).getFirst()), 1, Integer::sum);
            say("느린 명령 기록(SLOWLOG): %s", names);
            say("10ms 넘게 기다린 GET: %,d번", Arrays.stream(ns).filter(x -> x > 10_000_000).count());
        }
    }
}
