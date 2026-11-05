import java.util.Random;

/**
 * 01-02 실습 2 — 내 컴퓨터의 캐시 계층을 숫자로 보기
 * 크기가 다른 배열 안을 "무작위 순서로 한 칸씩 따라가며" 읽어요(포인터 추적).
 * 다음에 읽을 칸이 지금 읽은 값으로 정해지니, CPU가 미리 가져오거나 동시에 여러 개를 읽을 수 없어요.
 * 그래서 한 번 읽는 데 걸리는 시간 ≈ 그 크기의 데이터가 사는 곳(L1·L2·L3·RAM)의 지연 시간이에요.
 *
 * 실행: java CacheLatency.java
 * (큰 배열을 쓰니 힙이 부족하면: java -Xmx2g CacheLatency.java)
 */
public class CacheLatency {

    // Sattolo 알고리즘: 모든 칸을 정확히 한 번씩 도는 무작위 순환을 만들어요
    static int[] randomCycle(int n, Random rnd) {
        int[] next = new int[n];
        for (int i = 0; i < n; i++) next[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = rnd.nextInt(i);          // 0 ≤ j < i (i 자신은 고르지 않아요)
            int t = next[i]; next[i] = next[j]; next[j] = t;
        }
        return next;
    }

    static int chase(int[] next, long steps) {
        int p = 0;
        for (long s = 0; s < steps; s++) p = next[p];   // 이 한 줄이 측정 대상
        return p;
    }

    public static void main(String[] args) {
        long[] sizesKB = {16, 32, 128, 512, 1024, 2048, 4096, 16384, 65536, 262144};
        Random rnd = new Random(42);
        long steps = 20_000_000L;
        int sink = 0;

        System.out.println("  배열 크기   한 번 읽기(ns)");
        System.out.println("  ---------   --------------");
        for (long kb : sizesKB) {
            int n = (int) (kb * 1024 / 4);   // int 하나 = 4바이트
            int[] next = randomCycle(n, rnd);
            sink += chase(next, steps);      // 데우기(JIT 컴파일 + 캐시 채우기)
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                long t0 = System.nanoTime();
                sink += chase(next, steps);
                best = Math.min(best, System.nanoTime() - t0);
            }
            String size = kb % 1024 == 0 ? (kb / 1024) + " MB" : kb + " KB";
            System.out.printf("  %9s   %10.1f%n", size, (double) best / steps);
        }
        System.out.println("(무시해도 되는 값: " + sink + ")");
    }
}
