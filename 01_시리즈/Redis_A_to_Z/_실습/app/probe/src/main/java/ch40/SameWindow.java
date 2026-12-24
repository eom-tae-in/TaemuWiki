package ch40;

import lab.*;

import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 아홉 초 동안 원인이 다른 일 셋이 일어나요. 앱의 기록과 서버의 기록을 같은 초에 놓고 맞춰 봐요. */
public class SameWindow {
    record Slow(long second, double ms) { }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis("--latency-monitor-threshold", "3", "--enable-debug-command", "yes"); var road = new Relay(lab.port, 0)) {
            var redis = lab.cmd(); redis.set("lab05:x", "12");
            lab.cli("EVAL", "for i = 1, 300000 do redis.call('HSET', 'lab05:rides:all', i, 'B' .. (i % 500)) end", "0");
            lab.cli("DEBUG", "POPULATE", "6000000", "lab05:fill"); pause(500);
            try (var app = new Raw(road.port()); var other = new Raw(lab.port)) {
                other.ask("CLIENT", "SETNAME", "night-report");
                for (int i = 0; i < 2000; i++) app.ask("GET", "lab05:x");
                redis.slowlogReset(); lab.cli("LATENCY", "RESET");
                pause(1000 - System.currentTimeMillis() % 1000);                       // 초가 바뀔 때 시작
                long zero = System.currentTimeMillis() / 1000; var saw = new ConcurrentLinkedQueue<Slow>(); var count = new int[9];
                var saving = new ConcurrentSkipListSet<Integer>();
                Thread.ofPlatform().daemon().start(() -> { for (long n; (n = System.currentTimeMillis() / 1000 - zero) < 9; pause(100)) if (redis.info("persistence").contains("rdb_bgsave_in_progress:1")) saving.add((int) n); });
                var user = Thread.ofPlatform().start(() -> {
                    try {
                        // #region app
                        for (long now; (now = System.currentTimeMillis()) / 1000 - zero < 9; pause(2)) {
                            long t = System.nanoTime();
                            app.ask("GET", "lab05:x");
                            double ms = (System.nanoTime() - t) / 1e6;
                            count[(int) (now / 1000 - zero)]++;
                            if (ms > 5) saw.add(new Slow(now / 1000 - zero, ms));   // 느린 요청은 시각과 함께
                        }
                        // #endregion
                    } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
                });
                pause(1300); other.ask("HGETALL", "lab05:rides:all");
                pause(2000); redis.bgsave();
                pause(3700); road.delay(20_000); pause(400); road.delay(0);
                user.join();

                String[] left = new String[9], right = new String[9]; Arrays.fill(right, "");
                for (int s = 0; s < 9; s++) {
                    int sec = s; var in = saw.stream().filter(x -> x.second == sec).toList();
                    left[s] = in.isEmpty() ? "-" : "%d건, 가장 긴 것 %.0fms".formatted(in.size(), in.stream().mapToDouble(Slow::ms).max().orElseThrow());
                }
                for (Object o : redis.slowlogGet(50)) {
                    var e = (List<?>) o; int s = (int) ((Long) e.get(1) - zero);
                    if (s >= 0 && s < 9) right[s] += "SLOWLOG %s %.0fms%s  ".formatted(((List<?>) e.get(3)).getFirst(), ((Long) e.get(2)) / 1000.0, String.valueOf(e.get(5)).isEmpty() ? "" : " (" + e.get(5) + ")");
                }
                for (String line : lab.cli("--raw", "LATENCY", "HISTORY", "fork").split("\n(?=\\d{10})")) {
                    if (line.isBlank()) continue; var p = line.split("\n"); int s = (int) (Long.parseLong(p[0].strip()) - zero);
                    if (s >= 0 && s < 9) right[s] += "LATENCY fork " + p[1].strip() + "ms";
                }
                for (int s : saving) right[s] = (right[s].strip() + "  저장 중").strip();
                say("%s  %s  %s", pad("초", 3), pad("앱이 본 느린 요청", 26), "같은 초의 서버 기록");
                for (int s = 0; s < 9; s++) say("%s  %s  %s", pad("" + s, 3), pad(left[s], 26), right[s].isEmpty() ? "-" : right[s].strip());
            }
        }
    }
}
