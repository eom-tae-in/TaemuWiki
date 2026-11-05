import java.util.*;

/** 여러 스레드가 같은 빌더에 쓰면? */
public class Threads {
    static void run(String label, Appendable target, Runnable after) throws Exception {
        int threads = 4, each = 100_000;
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        Thread[] ts = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            ts[t] = new Thread(() -> {
                try { for (int i = 0; i < each; i++) target.append('x'); }
                catch (Throwable e) { errors.add(e); }
            });
            ts[t].start();
        }
        for (Thread t : ts) t.join();
        System.out.printf("%-14s 기대 길이 %,d → 실제 %,d, 예외 %d개 %s%n", label, threads * each,
                ((CharSequence) target).length(), errors.size(),
                errors.isEmpty() ? "" : "(" + errors.get(0).getClass().getSimpleName() + ")");
    }

    public static void main(String[] args) throws Exception {
        for (int round = 1; round <= 3; round++) {
            run("StringBuilder", new StringBuilder(), null);
            run("StringBuffer", new StringBuffer(), null);
        }
    }
}
