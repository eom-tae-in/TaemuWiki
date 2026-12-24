package ch12;

import lab.Lab;
import lab.Raw;
import lab.Relay;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 1KB 값을 2만 번 읽어요. 한 번에 묶는 수를 바꿔 가며 걸린 시간과 서버에 쌓인 답의 크기를 봐요. */
public class BatchSize {
    static final int N = 20_000;
    static volatile boolean on;
    static volatile long most, slowest;

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis("--client-output-buffer-limit", "normal 0 0 0"); var road = new Relay(lab.port, 200)) {
            lab.cmd().set("lab05:{A:S1}:info", "x".repeat(1000));
            measure(lab, road, 1000, 4000);                                                      // 몸풀기
            say("%10s %12s %18s %18s", "한 묶음", "모두 읽기", "서버에 쌓인 답(최대)", "옆 연결의 PING(최대)");
            for (int size : new int[]{1, 10, 100, 1000, N}) {
                double ms = measure(lab, road, size, size == 1 ? 2000 : N);
                say("%,10d %,10.0fms %16.1fMB %16.1fms%s", size, size == 1 ? ms * N / 2000 : ms, most / 1048576.0, slowest / 1000.0,
                        size == 1 ? "   (2천 번을 재서 열 배)" : "");
            }
        }
    }

    static double measure(Lab lab, Relay road, int size, int n) throws Exception {
        on = true; most = 0; slowest = 0;
        var watch = Thread.ofPlatform().start(() -> {
            var p = Pattern.compile("name=app .*?omem=(\\d+)");
            try (var w = new Raw(lab.port)) {
                while (on) {
                    var m = p.matcher(w.ask("CLIENT", "LIST")); if (m.find()) most = Math.max(most, Long.parseLong(m.group(1)));
                    long t = System.nanoTime(); w.ask("PING"); slowest = Math.max(slowest, (System.nanoTime() - t) / 1000);
                }
            } catch (Exception e) { throw new IllegalStateException(e); }
        });
        try (var a = new Raw(road.port())) {
            a.ask("CLIENT", "SETNAME", "app"); pause(50); slowest = 0;
            long t = System.nanoTime();
            // #region batch
            for (int done = 0; done < n; done += size) {
                for (int i = 0; i < size; i++) a.put("GET", "lab05:{A:S1}:info");
                a.flush();
                for (int i = 0; i < size; i++) a.take();     // 묶음 하나의 답을 다 받고 다음 묶음으로
            }
            // #endregion
            return (System.nanoTime() - t) / 1e6;
        } finally { on = false; watch.join(); }
    }
}
