import java.util.concurrent.atomic.*;

public class Quiz {
    public static void main(String[] args) {
        AtomicInteger a = new AtomicInteger(5);
        int x = a.getAndIncrement();
        int y = a.incrementAndGet();
        boolean c = a.compareAndSet(6, 100);
        int w = a.compareAndExchange(7, 10);
        int z = a.accumulateAndGet(3, Math::max);
        int u = a.updateAndGet(v -> v * 2);

        AtomicStampedReference<String> r = new AtomicStampedReference<>("A", 0);
        int[] h = new int[1];
        String seen = r.get(h);
        r.compareAndSet("A", "B", 0, 1);
        r.compareAndSet("B", "A", 1, 2);
        boolean ok = r.compareAndSet(seen, "C", h[0], h[0] + 1);

        System.out.println(x + " " + y + " " + c + " " + w + " " + z + " " + u + " " + ok + " " + r.getStamp());
    }
}
