import java.util.Arrays;
import java.util.Random;

/** JITWatch로 들여다볼 작은 프로그램. 일부러 세 가지를 넣었어요: 반반인 분기, 너무 큰 메서드, 지워지는 객체 */
public class Watched {
    record Point(int x, int y) { int sum() { return x + y; } }

    static final int[] DATA = new Random(1).ints(4096, 0, 100).toArray();
    static boolean split;            // true면 huge를 두 조각으로 나눈 것을 불러요

    /** ⓐ 절반은 참, 절반은 거짓 — CPU가 예측하지 못하는 분기 */
    static int coin(int v) { return v < 50 ? v * 3 : v - 7; }

    /** ⓑ 밖으로 새지 않는 객체 — 탈출 분석이 지울 수 있어요 */
    static int noEscape(int v) { return new Point(v, v + 1).sum(); }

    /** ⓒ 바이트코드가 325바이트를 넘는 뜨거운 메서드 — 인라인되지 않아요 */
    static int huge(int v) {
        int r = v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        return r;
    }

    /** 같은 계산을 절반짜리 메서드 두 번으로 — 하나하나는 325바이트보다 작아요 */
    static int half(int r, int v) {
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v; r = r * 31 + (r >>> 3); r ^= r << 5; r += v;
        return r;
    }
    static int hugeSplit(int v) { return half(half(v, v), v); }

    static long round() {
        long s = 0;
        if (split) { for (int v : DATA) s += coin(v) + noEscape(v) + hugeSplit(v); return s; }
        for (int v : DATA) s += coin(v) + noEscape(v) + huge(v);
        return s;
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].contains("정렬")) Arrays.sort(DATA);        // 분기를 예측하기 쉽게
        split = args.length > 0 && args[0].contains("나눔");
        long s = 0, best = Long.MAX_VALUE;
        for (int k = 0; k < 10; k++) {
            long t = System.nanoTime();
            for (int i = 0; i < 2_000; i++) s += round();
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("%-10s 원소당 %.2f ns (합계 %d)%n", args.length > 0 ? args[0] : "그대로", best / (2_000.0 * DATA.length), s);
        Thread.sleep(500);           // 진행 중인 컴파일이 끝나 로그가 온전히 남게
    }
}
