package agent;

import java.util.*;

public final class Timing {
    private static final ThreadLocal<Deque<Long>> STARTS = ThreadLocal.withInitial(ArrayDeque::new);
    public static void enter(String m) { STARTS.get().push(System.nanoTime()); }
    public static void exit(String m) {
        long ns = System.nanoTime() - STARTS.get().pop();
        System.out.printf("   [timing] %s %.2f ms%n", m, ns / 1e6);
    }
}
