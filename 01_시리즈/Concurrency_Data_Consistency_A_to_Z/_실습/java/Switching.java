import java.util.*;

/** 두 스레드가 각자 '내가 실제로 일한 시간'을 적어요. 시계를 계속 보다가 갑자기 훌쩍 지나 있으면 멈춰 있었던 거예요. */
public class Switching {
    record Run(long from, long to) {}               // 마이크로초

    static List<Run> watch(long start, long end) {
        var runs = new ArrayList<Run>();
        long from = System.nanoTime();
        while (from < start) from = System.nanoTime();
        long last = from;
        while (last < end) {
            long now = System.nanoTime();
            if (now - last > 200_000) {             // 0.2밀리초 넘게 건너뛰었으면 멈춰 있었어요
                runs.add(new Run((from - start) / 1000, (last - start) / 1000));
                from = now;
            }
            last = now;
        }
        runs.add(new Run((from - start) / 1000, (last - start) / 1000));
        return runs;
    }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 20; i++) watch(0, System.nanoTime() + 1_000_000);    // 몸풀기
        long start = System.nanoTime() + 30_000_000L, end = start + 60_000_000L; // 둘 다 뜬 뒤 60밀리초 동안
        var result = new ArrayList<List<Run>>(List.of(List.of(), List.of()));
        var threads = List.of(new Thread(() -> result.set(0, watch(start, end))),
                              new Thread(() -> result.set(1, watch(start, end))));
        for (var t : threads) t.start();
        for (var t : threads) t.join();
        for (int who = 0; who < 2; who++) {
            var line = new char[60];
            Arrays.fill(line, '·');
            for (var r : result.get(who))
                for (int ms = 0; ms < 60; ms++) if (r.from <= ms * 1000 + 500 && ms * 1000 + 500 < r.to) line[ms] = '■';
            System.out.println("AB".charAt(who) + " " + new String(line));
        }
        long both = 0;
        for (var a : result.get(0)) for (var b : result.get(1))
            both += Math.max(0, Math.min(a.to, b.to) - Math.max(a.from, b.from));
        System.out.printf("둘이 겹쳐서 일한 시간: %.1f ms / 60 ms%n", both / 1000.0);
        if (args.length > 0) for (var runs : result) {                           // 그림을 그릴 때 쓰는 원래 값
            var out = new StringJoiner(" ");
            for (var r : runs) out.add(r.from + "-" + r.to);
            System.out.println(out);
        }
    }
}
