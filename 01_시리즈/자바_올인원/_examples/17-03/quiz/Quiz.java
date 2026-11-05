import java.lang.management.ManagementFactory;

public class Quiz {
    record Point(int x, int y) {}
    static Point last;
    static final com.sun.management.ThreadMXBean T = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    static long local(int i) { Point p = new Point(i, i + 1); return p.x() + p.y(); }
    static long stored(int i) { Point p = new Point(i, i + 1); last = p; return p.x() + p.y(); }

    static long perOp(boolean store) {
        long acc = 0;
        for (int r = 0; r < 50; r++) for (int i = 0; i < 100_000; i++) acc += store ? stored(i) : local(i);   // 데우기
        long before = T.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 1_000_000; i++) acc += store ? stored(i) : local(i);
        long bytes = T.getCurrentThreadAllocatedBytes() - before;
        if (acc == 42) System.out.print("");
        return Math.round(bytes / 1_000_000.0);
    }

    public static void main(String[] args) {
        System.out.println(perOp(false) + " " + perOp(true));
    }
}
