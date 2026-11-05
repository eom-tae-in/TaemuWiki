import java.util.Set;

/**
 * 01-07 실습 1 — 같은 메서드가 점점 빨라져요 (JIT 워밍업)
 *
 *   java Warmup.java                 # 기본: 인터프리터로 시작해서 JIT이 컴파일
 *   java -Xint Warmup.java           # 인터프리터만 (JIT 끔)
 *   java -XX:+PrintCompilation Warmup.java | grep "Warmup::work"   # JIT이 언제 컴파일하나
 */
public class Warmup {
    // 측정 대상: 간단한 정수 계산을 만 번 반복
    static long work(int n) {
        long sum = 0;
        for (int i = 1; i <= n; i++) {
            sum += (long) i * i % 7;
        }
        return sum;
    }

    public static void main(String[] args) {
        Set<Integer> show = Set.of(1, 2, 3, 5, 10, 20, 50, 100, 200, 500, 1000, 2000);
        long sink = 0;
        for (int call = 1; call <= 2000; call++) {
            long t0 = System.nanoTime();
            sink += work(10_000);
            long ns = System.nanoTime() - t0;
            if (show.contains(call)) {
                System.out.printf("%5d번째 호출: %,9d ns%n", call, ns);
            }
        }
        System.out.println("(무시해도 되는 값: " + sink + ")");
    }
}
