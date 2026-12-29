/** 토큰 버킷과 고정 창을 같은 도착 시각에 돌려 봐요. 시계는 가짜(ms)라서 늘 같은 결과가 나와요. */
public class Limit {
    // region bucket
    /** 1초에 rate개씩 토큰이 차고, 최대 burst개까지 모여요. 토큰이 있어야 지나가요 */
    static final class Bucket {
        final double rate, burst; double tokens; long last;
        Bucket(double rate, double burst) { this.rate = rate; this.burst = burst; this.tokens = burst; }
        synchronized boolean allow(long nowMs) {
            tokens = Math.min(burst, tokens + (nowMs - last) * rate / 1000); last = nowMs;
            if (tokens < 1) return false; tokens--; return true;
        }
    }
    // endregion
    static final class Window { final int limit; long window = -1; int n; Window(int limit) { this.limit = limit; }
        boolean allow(long nowMs) { if (nowMs / 1000 != window) { window = nowMs / 1000; n = 0; } return n++ < limit; } }

    public static void main(String[] args) {
        // 0.9초부터 1.1초까지 200건이 몰려요. 한도는 초당 100건이에요
        Bucket bucket = new Bucket(100, 20); Window window = new Window(100); int b = 0, w = 0;
        for (int i = 0; i < 200; i++) { long t = 900 + i; if (bucket.allow(t)) b++; if (window.allow(t)) w++; }
        System.out.println("[한도 초당 100건, 0.2초 사이에 200건이 몰리면]");
        System.out.println("  고정 창(1초마다 초기화): " + w + "건 통과. 창의 경계에서 두 창의 몫을 한꺼번에 써요");
        System.out.println("  토큰 버킷(모아 둘 수 있는 최대 20): " + b + "건 통과");
        Bucket steady = new Bucket(100, 20); int pass = 0; for (int t = 0; t < 10_000; t += 3) if (steady.allow(t)) pass++;
        System.out.println("[초당 333건이 10초 동안] 토큰 버킷 " + pass + "건 통과 (초당 약 " + pass / 10 + "건)");
        // 줄에 세우면? 초당 100건을 처리하는데 초당 130건이 와요
        System.out.print("[막지 않고 줄에 세우면] 초당 130건이 오고 100건을 처리할 때 새 손님의 기다림: ");
        for (int s : new int[] {10, 60, 300}) System.out.printf("%d초 뒤 %.0f초  ", s, s * 30 / 100.0); System.out.println();
    }
}
