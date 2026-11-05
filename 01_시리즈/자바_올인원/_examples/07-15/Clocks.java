/** nanoTime vs currentTimeMillis */
public class Clocks {
    public static void main(String[] args) throws Exception {
        long wall = System.currentTimeMillis();
        long mono = System.nanoTime();
        System.out.println("① currentTimeMillis = " + wall + " (1970년부터 ms, 벽시계)");
        System.out.println("   nanoTime          = " + mono + " (기준 없는 ns, 경과 시간용)");

        // ② 경과 시간은 nanoTime으로
        long t0 = System.nanoTime();
        long sum = 0; for (int i = 0; i < 10_000_000; i++) sum += i;
        long elapsedNs = System.nanoTime() - t0;
        System.out.printf("② 1천만 번 더하기: %.3f ms (sum=%d)%n", elapsedNs / 1e6, sum);

        // ③ nanoTime의 기준값은 의미 없어요 — 두 JVM, 두 번 실행에서 완전히 달라요
        System.out.println("③ nanoTime은 두 '시각'의 차이만 의미 있음. 절대값으로 시간/날짜를 만들면 안 됨");

        // ④ currentTimeMillis는 NTP 보정·서머타임으로 '거꾸로 갈' 수도 있어요
        System.out.println("④ 경과 측정에 currentTimeMillis를 쓰면 시계 보정 시 음수가 나올 수 있음 → nanoTime");
    }
}
