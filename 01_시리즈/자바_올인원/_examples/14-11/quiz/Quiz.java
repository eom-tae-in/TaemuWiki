import java.util.concurrent.ConcurrentHashMap;

public class Quiz {
    public static void main(String[] args) {
        ConcurrentHashMap<String, Integer> m = new ConcurrentHashMap<>();
        m.put("a", 1);
        Integer r1 = m.putIfAbsent("a", 2);
        Integer r2 = m.computeIfAbsent("b", k -> 3);
        Integer r3 = m.computeIfPresent("a", (k, v) -> null);
        Integer r4 = m.merge("b", 10, Integer::sum);
        Integer r5 = m.merge("c", 5, Integer::sum);
        boolean npe = false;
        try { m.put("d", null); } catch (NullPointerException e) { npe = true; }
        System.out.println(r1 + " " + r2 + " " + r3 + " " + r4 + " " + r5 + " " + npe + " " + m);
    }
}
