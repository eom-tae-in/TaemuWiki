import java.util.*;
import java.util.function.ToIntBiFunction;

/**
 * 로드밸런서가 서버를 고르는 방법들을 숫자로 견줘요. 네트워크 없이 계산만 해요.
 *   java Pick.java balls    아무 데나 하나 고르기와 두 개 중 고르기
 *   java Pick.java old      조금 지난 정보를 보고 고를 때
 *   java Pick.java ring     서버가 한 대 늘 때 자리가 바뀌는 열쇠
 */
class Pick {
    static final Random dice = new Random(20);

    public static void main(String[] a) {
        switch (a[0]) { case "balls" -> balls(); case "old" -> old(); case "ring" -> ring(); }
    }

    /** 서버 100대에 요청 10만 개를 던져요. 평균은 1,000개예요 */
    static void balls() {
        for (int look : new int[]{1, 2, 3, 100}) {
            int[] n = new int[100];
            for (int k = 0; k < 100_000; k++) {
                int b = dice.nextInt(100);
                for (int i = 1; i <= look; i++) { int c = look == 100 ? i - 1 : i == look ? b : dice.nextInt(100); if (n[c] < n[b]) b = c; }
                n[b]++;
            }
            System.out.printf("%3d개를 보고 고르기   가장 많은 서버 %,d개, 가장 적은 서버 %,d개%n", look, Arrays.stream(n).max().getAsInt(), Arrays.stream(n).min().getAsInt());
        }
    }

    /** 서버 100대. 1,000개가 올 때마다 한 번 숫자를 새로 봐요. 그동안 서버마다 11개씩 끝내요 */
    static void old() {
        for (int look : new int[]{100, 1, 2}) {
            int[] now = new int[100]; Arrays.setAll(now, i -> 20 + dice.nextInt(10)); int most = 0;
            for (int round = 0; round < 200; round++) {
                int[] seen = now.clone();                                      // 조금 지난 정보예요
                for (int k = 0; k < 1_000; k++) {
                    int b = look == 100 ? least(seen) : dice.nextInt(100);
                    if (look == 2) { int c = dice.nextInt(100); if (seen[c] < seen[b]) b = c; }
                    now[b]++; most = Math.max(most, now[b]);
                }
                for (int i = 0; i < 100; i++) now[i] = Math.max(0, now[i] - 11);
            }
            System.out.printf("%-14s 한 서버에 가장 많이 쌓인 수 %,d개%n", look == 100 ? "가장 적은 곳" : look == 1 ? "아무 데나" : "둘 중 적은 곳", most);
        }
    }
    /** 가장 적은 서버. 같은 수면 그 가운데 아무 데나 골라요 */
    static int least(int[] n) { int b = 0, same = 0; for (int i = 0; i < n.length; i++) { if (n[i] < n[b]) { b = i; same = 1; } else if (n[i] == n[b] && dice.nextInt(++same) == 0) b = i; } return b; }

    /** 열쇠 10만 개를 서버 4대에 나눈 뒤 한 대를 더해요 */
    static void ring() {
        int keys = 100_000;
        ToIntBiFunction<Integer, Integer> rest = (k, n) -> Math.floorMod(mix(k), n);
        System.out.printf("나머지로 고르기       자리가 바뀐 열쇠 %.1f%%%n", moved(keys, rest));
        for (int dots : new int[]{1, 10, 100, 1000}) {
            var four = circle(4, dots); var five = circle(5, dots);
            int[] n = new int[4]; for (int k = 0; k < keys; k++) n[find(four, k)]++;
            System.out.printf("고리, 점 %,5d개씩    자리가 바뀐 열쇠 %.1f%%   서버마다 %s%n", dots, moved(keys, (k, s) -> find(s == 4 ? four : five, k)), Arrays.toString(n));
        }
    }
    static double moved(int keys, ToIntBiFunction<Integer, Integer> at) {
        int m = 0; for (int k = 0; k < keys; k++) if (at.applyAsInt(k, 4) != at.applyAsInt(k, 5)) m++; return 100.0 * m / keys;
    }
    static TreeMap<Integer, Integer> circle(int servers, int dots) {
        var c = new TreeMap<Integer, Integer>();
        for (int s = 0; s < servers; s++) for (int d = 0; d < dots; d++) c.put(mix(s * 1_000_003 + d + 77_777_777), s);
        return c;
    }
    static int find(TreeMap<Integer, Integer> c, int key) { var e = c.ceilingEntry(mix(key)); return (e == null ? c.firstEntry() : e).getValue(); }
    static int mix(int x) { x ^= x >>> 16; x *= 0x85ebca6b; x ^= x >>> 13; x *= 0xc2b2ae35; return x ^ x >>> 16; }     // 숫자를 고르게 흩뜨려요
}
