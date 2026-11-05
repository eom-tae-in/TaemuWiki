/**
 * 예외의 비용 분해: 무엇이 비싼가? (손으로 짠 대략적 측정 — 정확한 측정은 JMH로)
 *  - try 블록 자체          - 예외 객체 생성(스택 깊이별)      - 스택 트레이스 끈 예외
 *  - 미리 만든 예외 던지기   - getStackTrace()로 꺼내기          - 여러 프레임 되감기
 */
public class ExceptionCost {
    static volatile Object sink;                          // JIT이 계산을 지우지 못하게
    static final RuntimeException PREMADE = new RuntimeException("미리 만든 예외", null, false, false) {};

    static class Light extends RuntimeException {
        Light() { super("가벼움", null, false, false); }  // 스택 트레이스 기록 안 함
    }

    // 깊이 d까지 내려가서 task 실행
    static Object atDepth(int d, java.util.function.Supplier<Object> task) {
        return d == 0 ? task.get() : atDepth(d - 1, task);
    }

    static long measure(String label, int iters, Runnable r) {
        for (int i = 0; i < iters / 5; i++) r.run();     // 워밍업
        long t0 = System.nanoTime();
        for (int i = 0; i < iters; i++) r.run();
        long ns = (System.nanoTime() - t0) / iters;
        System.out.printf("  %-44s %8d ns/회%n", label, ns);
        return ns;
    }

    static int plain(int x) { return x * 31 + 7; }
    static int withTry(int x) { try { return x * 31 + 7; } catch (RuntimeException e) { return -1; } }
    static void throwPremadeAt(int d) { if (d == 0) throw PREMADE; throwPremadeAt(d - 1); }
    static int returnAt(int d) { if (d == 0) return 1; return returnAt(d - 1) + 1; }      // 비교: 예외 없이 되돌아오기

    public static void main(String[] args) {
        System.out.println("① try 블록 자체 (예외 안 남)");
        measure("try 없이 계산", 20_000_000, () -> sink = plain((int) System.nanoTime()));
        measure("try 안에서 계산", 20_000_000, () -> sink = withTry((int) System.nanoTime()));

        System.out.println("(기준) 깊이 d까지 내려갔다 오기만 — 아래 값에서 이만큼은 재귀 비용");
        for (int d : new int[] {0, 10, 100, 1000})
            measure("깊이 " + d + "까지 호출만", d >= 1000 ? 20_000 : 200_000, () -> sink = atDepth(d, () -> PREMADE));

        System.out.println("② 예외 객체 생성 — 스택이 깊을수록 비싸요");
        for (int d : new int[] {0, 10, 100, 1000})
            measure("new RuntimeException() @ 깊이 " + d, d >= 1000 ? 20_000 : 200_000,
                    () -> sink = atDepth(d, () -> new RuntimeException("x")));

        System.out.println("③ 스택 트레이스 끈 예외");
        for (int d : new int[] {0, 1000})
            measure("new Light() @ 깊이 " + d, d >= 1000 ? 20_000 : 200_000, () -> sink = atDepth(d, Light::new));

        System.out.println("④ 생성 + getStackTrace()로 꺼내기");
        measure("new + getStackTrace() @ 깊이 100", 50_000,
                () -> sink = atDepth(100, () -> new RuntimeException("x").getStackTrace()));

        System.out.println("⑤ 던지고 잡기 (미리 만든 예외 → 생성 비용 없음, 되감기만)");
        for (int d : new int[] {10, 100})
            measure("(기준) " + d + "프레임 정상 return", 200_000, () -> sink = returnAt(d));
        for (int d : new int[] {0, 10, 100})
            measure("throw PREMADE, " + d + "프레임 되감기", 200_000, () -> {
                try { throwPremadeAt(d); } catch (RuntimeException e) { sink = e; }
            });
    }
}
