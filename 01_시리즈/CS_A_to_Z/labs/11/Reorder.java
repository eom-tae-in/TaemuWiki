import java.util.concurrent.atomic.AtomicInteger;

/** 두 스레드가 저마다 "내 것을 쓰고, 남의 것을 읽어요". 둘 다 0을 읽는 일은 한 줄로 세운 어떤 순서로도 불가능해요. */
public class Reorder {
    static class Plain    { int x, y, r1, r2; }
    static class Volatile { volatile int x, y; int r1, r2; }

    static final int N = 1_000, BATCHES = 3_000;                    // 천 판씩 3천 번
    static final AtomicInteger turn = new AtomicInteger();

    static void meet(int target) { turn.incrementAndGet(); while (turn.get() < target) Thread.onSpinWait(); }

    static int plain() throws Exception {
        turn.set(0); int[] both = {0};
        var s = new Plain[N]; for (int i = 0; i < N; i++) s[i] = new Plain();
        var other = new Thread(() -> { for (int b = 0; b < BATCHES; b++) { meet(4 * b + 2); for (var c : s) { c.y = 1; c.r2 = c.x; } meet(4 * b + 4); } });
        other.start();
        for (int b = 0; b < BATCHES; b++) {
            if (b > 0) for (var c : s) { if (c.r1 == 0 && c.r2 == 0) both[0]++; c.x = c.y = c.r1 = c.r2 = 0; }
            meet(4 * b + 2); for (var c : s) { c.x = 1; c.r1 = c.y; } meet(4 * b + 4);
        }
        other.join(); return both[0];
    }

    static int vol() throws Exception {
        turn.set(0); int[] both = {0};
        var s = new Volatile[N]; for (int i = 0; i < N; i++) s[i] = new Volatile();
        var other = new Thread(() -> { for (int b = 0; b < BATCHES; b++) { meet(4 * b + 2); for (var c : s) { c.y = 1; c.r2 = c.x; } meet(4 * b + 4); } });
        other.start();
        for (int b = 0; b < BATCHES; b++) {
            if (b > 0) for (var c : s) { if (c.r1 == 0 && c.r2 == 0) both[0]++; c.x = c.y = c.r1 = c.r2 = 0; }
            meet(4 * b + 2); for (var c : s) { c.x = 1; c.r1 = c.y; } meet(4 * b + 4);
        }
        other.join(); return both[0];
    }

    public static void main(String[] args) throws Exception {
        System.out.printf("%,d판 가운데 둘 다 0을 읽은 판:  평범한 필드 %,d,  volatile %,d%n", N * (BATCHES - 1), plain(), vol());
    }
}
