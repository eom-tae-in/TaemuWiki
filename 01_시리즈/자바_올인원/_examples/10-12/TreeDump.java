import java.lang.reflect.Field;
import java.util.*;

/** TreeMap 내부의 레드-블랙 트리를 리플렉션으로 그리기 — 실행: java --add-opens java.base/java.util=ALL-UNNAMED */
public class TreeDump {
    static Field ROOT, LEFT, RIGHT, COLOR, KEY;
    static {
        try {
            ROOT = TreeMap.class.getDeclaredField("root"); ROOT.setAccessible(true);
            Class<?> e = Class.forName("java.util.TreeMap$Entry");
            LEFT = e.getDeclaredField("left"); RIGHT = e.getDeclaredField("right");
            COLOR = e.getDeclaredField("color"); KEY = e.getDeclaredField("key");
            for (Field f : new Field[]{LEFT, RIGHT, COLOR, KEY}) f.setAccessible(true);
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }
    static String show(Object n) throws Exception {               // 키(색) [왼쪽, 오른쪽]
        if (n == null) return "·";
        String c = (boolean) COLOR.get(n) ? "B" : "R";             // TreeMap: BLACK = true
        Object l = LEFT.get(n), r = RIGHT.get(n);
        String me = KEY.get(n) + c;
        return (l == null && r == null) ? me : me + "[" + show(l) + ", " + show(r) + "]";
    }
    static int height(Object n) throws Exception { return n == null ? 0 : 1 + Math.max(height(LEFT.get(n)), height(RIGHT.get(n))); }

    public static void main(String[] args) throws Exception {
        TreeMap<Integer, String> t = new TreeMap<>();
        for (int k : new int[]{10, 20, 30, 15, 25, 5, 1}) {
            t.put(k, "v" + k);
            System.out.printf("put %2d → %s%n", k, show(ROOT.get(t)));
        }

        // 높이: 1..n 순서대로 넣어도 균형이 유지된다 (단순 이진 탐색 트리라면 높이 n)
        for (int n : new int[]{1_000, 1_000_000}) {
            TreeMap<Integer, Integer> seq = new TreeMap<>();
            for (int i = 0; i < n; i++) seq.put(i, i);
            TreeMap<Integer, Integer> rnd = new TreeMap<>();
            long x = 88172645463325252L;
            while (rnd.size() < n) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; rnd.put((int) (x >>> 33), 0); }
            System.out.printf("n=%,d: 순서대로 넣은 트리 높이 %d, 무작위로 넣은 트리 높이 %d (log2 n ≈ %.1f, 상한 2·log2(n+1) ≈ %.1f)%n",
                    n, height(ROOT.get(seq)), height(ROOT.get(rnd)), Math.log(n) / Math.log(2), 2 * Math.log(n + 1) / Math.log(2));
        }
    }
}
