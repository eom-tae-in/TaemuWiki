import java.util.*;

/** 같은 원소를, 같은 횟수만큼, 같은 기계어로 더한다. 바뀌는 것은 방문 순서뿐이다. */
public class AccessOrder {
    static final int ACCESSES = 1 << 24;                       // 약 1,678만 번. 모든 실험에서 같다

    // region sum
    /** 순서 표 order에 적힌 차례대로 읽는다. 순차든 무작위든 이 반복문 하나를 쓴다. */
    static long sum(int[] data, int[] order) {
        long s = 0;
        for (int round = ACCESSES / order.length; round > 0; round--)
            for (int i = 0; i < order.length; i++) s += data[order[i]];
        return s;
    }
    // endregion

    // region order
    /** 간격 step으로 건너뛰며, 빠짐없이 한 번씩 방문하는 순서 */
    static int[] stride(int n, int step) {
        int[] o = new int[n]; int k = 0;
        for (int start = 0; start < step; start++) for (int i = start; i < n; i += step) o[k++] = i;
        return o;
    }
    static int[] random(int n) {
        int[] o = stride(n, 1); Random r = new Random(7);
        for (int i = n - 1; i > 0; i--) { int j = r.nextInt(i + 1); int t = o[i]; o[i] = o[j]; o[j] = t; }
        return o;
    }
    // endregion

    public static void main(String[] args) {
        System.out.println("접근 횟수 " + ACCESSES + "번으로 고정. 접근 한 번의 시간(ns), 7번 잰 가운데 값 [가장 빠름~가장 느림]");
        for (int n : new int[]{1 << 12, 1 << 24}) {
            int[] data = new int[n]; for (int i = 0; i < n; i++) data[i] = i & 0xFF;
            Map<String, int[]> orders = new LinkedHashMap<>();
            orders.put("차례대로", stride(n, 1));
            orders.put("16칸(64바이트)씩", stride(n, 16));
            orders.put("1024칸(4KiB)씩", stride(n, 1024));
            orders.put("무작위", random(n));
            Map<String, List<Double>> times = new LinkedHashMap<>();
            orders.keySet().forEach(name -> times.put(name, new ArrayList<>()));
            long expected = sum(data, orders.get("차례대로"));
            for (int rep = -3; rep < 7; rep++) {                // 앞의 세 번은 준비 운동이라 버린다
                List<String> names = new ArrayList<>(orders.keySet());
                Collections.shuffle(names, new Random(rep));    // 재는 순서도 섞는다
                for (String name : names) {
                    long t0 = System.nanoTime(); long s = sum(data, orders.get(name)); long t1 = System.nanoTime();
                    if (s != expected) throw new AssertionError("같은 원소를 더했으니 합이 같아야 해요");
                    if (rep >= 0) times.get(name).add((t1 - t0) / (double) ACCESSES);
                }
            }
            System.out.printf("%n배열 %,d칸 = %,dKiB%n", n, n / 256);
            times.forEach((name, t) -> { Collections.sort(t); System.out.printf("  %-16s %6.2f  [%.2f~%.2f]%n", name, t.get(3), t.get(0), t.get(6)); });
        }
    }
}
