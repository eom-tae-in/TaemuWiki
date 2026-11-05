import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class Quiz {
    public static void main(String[] args) {
        int h = 0x10000 * 5;
        System.out.println((h & 15) + " " + ((h ^ (h >>> 16)) & 15) + " " + Integer.toHexString(h));

        Map<String, Integer> m = new HashMap<>();
        m.put("Aa", 1);
        m.put("BB", 2);
        System.out.println(("Aa".hashCode() == "BB".hashCode()) + " " + m.get("BB") + " " + m.size());

        String r;
        try {
            m.computeIfAbsent("C", k -> m.put("D", 4));
            r = "ok";
        } catch (ConcurrentModificationException e) {
            r = "CME";
        }
        System.out.println(r + " " + m.containsKey("D") + " " + m.containsKey("C"));

        AtomicInteger n = new AtomicInteger(5);
        System.out.println(n.getAndIncrement() + " " + n.incrementAndGet() + " " + n.compareAndSet(6, 0) + " " + n.get());
    }
}
