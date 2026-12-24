package ch41;

import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 캐시에 메모리를 두 배씩 더 줘요. 적중률도 두 배씩 오를까요? */
public class MoreMemory {
    static final int STATIONS = 20_000, READS = 40_000;

    /** 인기 있는 곳일수록 많이 물어요. i번째로 인기 있는 곳은 첫째의 1/i만큼이에요. */
    public static int[] popular(int n, int stations, Random r) {
        double[] sum = new double[stations]; double s = 0; for (int i = 0; i < stations; i++) sum[i] = s += 1.0 / (i + 1);
        int[] out = new int[n]; for (int i = 0; i < n; i++) { int k = Arrays.binarySearch(sum, r.nextDouble() * s); out[i] = k < 0 ? -k - 1 : k; }
        return out;
    }
    public static void main(String[] args) {
        String body = "x".repeat(900); double before = -1; int beforeMb = 0;
        for (int mb : new int[]{1, 2, 4, 8, 16}) {
            try (var lab = Lab.redis("--maxmemory-policy", "allkeys-lfu")) {
                var redis = lab.cmd(); redis.ping();
                String mem = redis.info("memory"); int p = mem.indexOf("used_memory:") + 12; long base = Long.parseLong(mem.substring(p, mem.indexOf('\r', p)));
                redis.configSet("maxmemory", String.valueOf(base + mb * 1024L * 1024));
                int db = 0; var r = new Random(41); int[] asks = popular(READS * 2, STATIONS, r);
                for (int i = 0; i < asks.length; i++) {
                    if (i == READS) db = 0;                                          // 앞의 절반은 채우는 데 써요
                    String k = "lab05:{A:S" + asks[i] + "}:info";
                    if (redis.get(k) == null) { db++; redis.set(k, body); }
                }
                double hit = 100.0 * (READS - db) / READS;
                say("%2dMB  담긴 대여소 %,6d곳  적중률 %4.1f%%  DB로 간 요청 %,6d번%s", mb, redis.dbsize(), hit, db,
                        before < 0 ? "" : "  1MB마다 +%.1f%%p".formatted((hit - before) / (mb - beforeMb)));
                before = hit; beforeMb = mb;
            }
        }
    }
}
