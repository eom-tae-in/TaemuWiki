/**
 * 04-02 🔬 — 객체 100만 개는 메모리를 얼마나 쓸까?
 *   javac -d out Point.java Footprint.java && java -XX:+UseSerialGC -Xms512m -Xmx512m -cp out Footprint
 */
public class Footprint {
    static long used() {
        System.gc(); System.gc();
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }
    public static void main(String[] args) {
        int n = 1_000_000;
        Point[] warm = new Point[n];         // 연습 한 바퀴: 측정에 끼어드는 일회성 할당을 미리 치워요
        for (int i = 0; i < n; i++) warm[i] = new Point(i, i);
        warm = null;
        Point[] arr = new Point[n];          // 참조 칸 100만 개 (먼저 만들어 둠)
        used();
        long before = used();
        for (int i = 0; i < n; i++) arr[i] = new Point(i, i);
        long after = used();
        System.out.printf("Point 객체 %,d개: %,d바이트 → 객체 하나에 약 %.1f바이트%n",
                n, after - before, (after - before) / (double) n);
        System.out.println(arr[n - 1].x);    // arr가 끝까지 살아 있게
    }
}
