import java.nio.file.*;

/** 두 스레드가 같은 숫자를 1씩 올려요. 코어가 하나여도 순서가 섞이는지 봐요. */
public class OneCore {
    static int count;             // 두 스레드가 함께 쓰는 값
    static volatile double sink;  // 계산을 지워 버리지 못하게 결과를 버리는 곳

    static void slowWork(int seed) {
        double x = seed;
        for (int i = 0; i < 300; i++) x = Math.sqrt(x + i);
        sink = x;
    }

    public static void main(String[] args) throws Exception {
        int cores = Runtime.getRuntime().availableProcessors(), each = 300_000;
        var pauses = new java.util.concurrent.atomic.LongAdder();
        Runnable work = () -> {
            // #region work
            for (int i = 0; i < each; i++) {
                int seen = count;   // ① 읽고
                slowWork(seen);     // ② 잠깐 계산하고
                count = seen + 1;   // ③ 읽었던 값에 하나 더해서 써요
            }
            // #endregion
            pauses.add(pausedByOs());
        };
        var a = new Thread(work, "A");
        var b = new Thread(work, "B");
        a.start(); b.start();
        a.join();  b.join();
        System.out.printf("코어 %d개: 기대 %,d, 실제 %,d, 사라짐 %,d번",
                cores, each * 2, count, each * 2 - count);
        System.out.println(pauses.sum() > 0 ? ", 강제로 멈춘 횟수 " + pauses.sum() : "");
    }

    /** 운영체제가 이 스레드를 강제로 멈춘 횟수. 리눅스에서만 읽을 수 있어요. */
    static long pausedByOs() {
        try (var lines = Files.lines(Path.of("/proc/thread-self/status"))) {
            return lines.filter(l -> l.startsWith("nonvoluntary_ctxt_switches"))
                    .mapToLong(l -> Long.parseLong(l.replaceAll("\\D", ""))).sum();
        } catch (Exception notLinux) { return 0; }
    }
}
