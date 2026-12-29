import java.util.*;

/** 나누는 기준에 따라 몫이 얼마나 고른지, 조각을 하나 더할 때 얼마나 옮겨야 하는지 계산해요. DB는 쓰지 않아요. */
public class Shard {
    static int hash(String s) { int h = 0x811c9dc5; for (byte b : s.getBytes()) h = (h ^ (b & 255)) * 16777619; h ^= h >>> 16; h *= 0x85ebca6b; h ^= h >>> 13; return h & 0x7fffffff; }
    // region rendezvous
    /** 조각마다 점수를 매겨 가장 높은 곳에 둬요. 조각이 하나 늘면 그 조각이 이긴 열쇠만 옮겨 가요 */
    static int highest(String key, int shards) {
        int best = 0, top = -1;
        for (int s = 0; s < shards; s++) { int score = hash(s + "/" + key); if (score > top) { top = score; best = s; } }
        return best;
    }
    // endregion
    public static void main(String[] args) {
        int regions = 20, shards = 4, requests = 400_000; Random rnd = new Random(1); double[] sum = new double[regions]; double t = 0;
        for (int i = 0; i < regions; i++) sum[i] = t += 1.0 / (i + 1);
        long[] byRegion = new long[shards], byBike = new long[shards], byPlaced = new long[shards];
        int[] place = new int[regions]; double[] load = new double[shards];                                   // 큰 지역부터 가장 한가한 조각에 놓아요
        for (int r = 0; r < regions; r++) { int s = 0; for (int i = 1; i < shards; i++) if (load[i] < load[s]) s = i; place[r] = s; load[s] += 1.0 / (r + 1); }
        for (int k = 0; k < requests; k++) {
            double x = rnd.nextDouble() * t; int r = 0; while (sum[r] < x) r++; int bike = rnd.nextInt(2_000);
            byRegion[hash("R" + r) % shards]++; byPlaced[place[r]]++; byBike[hash("R" + r + "/B" + bike) % shards]++;
        }
        System.out.printf("[요청 %,d건, 지역 %d개, 조각 %d개] 가장 큰 지역이 %.0f%%%n", requests, regions, shards, 100 / t);
        show("지역으로 해시", byRegion, "한 지역의 조회는 조각 1개"); show("지역을 골라 배치", byPlaced, "한 지역의 조회는 조각 1개"); show("지역+자전거로 해시", byBike, "한 지역의 조회는 조각 4개 모두");
        int keys = 100_000, mod = 0, hrw = 0;
        for (int k = 0; k < keys; k++) { String key = "B" + k; if (hash(key) % 4 != hash(key) % 5) mod++; if (highest(key, 4) != highest(key, 5)) hrw++; }
        System.out.printf("[조각을 4개에서 5개로]%n  나머지 연산: %.0f%%가 이사   점수 비교(랑데부): %.0f%%가 이사%n", 100.0 * mod / keys, 100.0 * hrw / keys);
    }
    static void show(String name, long[] n, String cost) {
        long all = Arrays.stream(n).sum(), max = Arrays.stream(n).max().orElse(0); StringBuilder b = new StringBuilder(); for (long v : n) b.append("%4.0f%%".formatted(100.0 * v / all));
        System.out.printf("  %-14s %s   가장 바쁜 조각 = 평균의 %.1f배.  %s%n", name, b, max * (double) n.length / all, cost);
    }
}
