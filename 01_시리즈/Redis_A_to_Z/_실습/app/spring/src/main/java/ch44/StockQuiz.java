package ch44;

import java.util.*;

import static lab.Lab.*;

/** 연습문제 44: 매장 1,200곳, 상품 50,000개의 재고 지도. 키를 "상품과 조각"으로 자를까요, "상품" 하나로 둘까요? 시계는 계산으로 돌려요. */
public class StockQuiz {
    static final int STORES = 1_200, ITEMS = 50_000, TILES = 150, PER_SECOND = 100, SECONDS = 120, LIFE = 10_000, SCREEN = 6;

    public static void main(String[] args) {
        int[] asks = popular(PER_SECOND * SECONDS, new Random(44)); var r = new Random(7);
        var cut = new HashMap<Long, Long>(); var whole = new HashMap<Integer, Long>();
        long cutKeys = 0, cutHit = 0, cutTrips = 0, wholeHit = 0; int n = asks.length;
        for (int v = 0; v < n; v++) {
            long now = v * 1000L / PER_SECOND; int item = asks[v], first = r.nextInt(TILES - SCREEN); boolean miss = false;
            for (int t = 0; t < SCREEN; t++) {                       // 화면 하나가 조각 6개를 봐요
                long k = item * 1000L + first + t; Long at = cut.get(k); cutKeys++;
                if (at != null && now - at < LIFE) cutHit++; else { cut.put(k, now); miss = true; }
            }
            if (miss) cutTrips++;
            Long at = whole.get(item); if (at != null && now - at < LIFE) wholeHit++; else whole.put(item, now);
        }
        long end = SECONDS * 1000L; int perStore = 12;                // 매장 하나에 "S0001":3, 만큼
        long cutLive = cut.values().stream().filter(a -> end - a < LIFE).count(), wholeLive = whole.values().stream().filter(a -> end - a < LIFE).count();
        say("상품과 조각  화면당 키 %d개, 응답 %,d바이트, 살아 있는 키 %,d개\n             키 적중률 %4.1f%%, 원본에 가는 화면 %4.1f%%", SCREEN, SCREEN * STORES / TILES * perStore, cutLive, 100.0 * cutHit / cutKeys, 100.0 * cutTrips / n);
        say("상품 하나    화면당 키 1개, 응답 %,d바이트, 살아 있는 키 %,d개\n             키 적중률 %4.1f%%, 원본에 가는 화면 %4.1f%%", STORES * perStore, wholeLive, 100.0 * wholeHit / n, 100.0 * (n - wholeHit) / n);
    }
    /** i번째로 인기 있는 상품은 첫째의 1/i만큼 물어요. */
    static int[] popular(int n, Random r) {
        double[] sum = new double[ITEMS]; double s = 0; for (int i = 0; i < ITEMS; i++) sum[i] = s += 1.0 / (i + 1);
        int[] out = new int[n]; for (int i = 0; i < n; i++) { int k = Arrays.binarySearch(sum, r.nextDouble() * s); out[i] = k < 0 ? -k - 1 : k; }
        return out;
    }
}
