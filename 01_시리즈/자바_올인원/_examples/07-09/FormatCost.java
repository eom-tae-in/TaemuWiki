/** String.format은 얼마나 비쌀까 (대략적 비교, JMH 아님) */
public class FormatCost {
    public static void main(String[] args) {
        long sink = 0;
        for (int round = 1; round <= 4; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 1_000_000; i++) sink += ("id=" + i + ", name=user" + (i % 100)).length();
            long t1 = System.nanoTime();
            for (int i = 0; i < 1_000_000; i++) sink += String.format("id=%d, name=user%d", i, i % 100).length();
            long t2 = System.nanoTime();
            for (int i = 0; i < 1_000_000; i++) sink += "id=%d, name=user%d".formatted(i, i % 100).length();
            long t3 = System.nanoTime();
            System.out.printf("%d회차  + : %4d ms   String.format : %5d ms   formatted : %5d ms%n",
                    round, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, (t3 - t2) / 1_000_000);
        }
        System.out.println(sink);
    }
}
