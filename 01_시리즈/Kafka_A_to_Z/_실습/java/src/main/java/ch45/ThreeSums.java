package ch45;

import static lab.Lab.*;

/** 가정한 수로 하는 계산이에요. 재어 본 값이 아니에요. */
public class ThreeSums {
    // #region sums
    /** 밀린 것을 다 푸는 데 걸리는 시간(초). 들어오는 것이 더 많으면 끝나지 않아요. */
    static double drain(double backlog, double in, double out) {
        return out > in ? backlog / (out - in) : Double.POSITIVE_INFINITY;
    }

    /** 레코드만 센 디스크(십진 GB) */
    static double disk(double perSecond, double bytes, double days, int copies) {
        return perSecond * bytes * 86_400 * days * copies / 1e9;
    }

    /** 파티션을 가진 소비자의 수. 나머지는 놀아요. */
    static int working(int partitions, int consumers) {
        return Math.min(partitions, consumers);
    }
    // #endregion

    public static void main(String[] args) {
        say("1. 밀린 것이 풀리는 시간");
        for (int out : new int[] {240, 200, 180}) {
            double t = drain(12_000, 180, out);
            say("   12,000건 밀림, 초마다 180건 들어오고 %d건 끝냄 → %s", out, Double.isInfinite(t) ? "안 풀려요" : "%.0f초".formatted(t));
        }
        say("2. 디스크 (초마다 1,000건 × 500바이트)");
        say("   하루 %.1fGB → 7일 %.1fGB → 세 벌 %.1fGB", disk(1000, 500, 1, 1), disk(1000, 500, 7, 1), disk(1000, 500, 7, 3));
        say("3. 서버를 늘릴 때 (파티션 6개, 서버마다 소비자 2명, DB 연결 10개)");
        for (int pods : new int[] {3, 6}) say("   서버 %d대 → 소비자 %d명, 일하는 소비자 %d명, DB 연결은 많으면 %d개", pods, pods * 2, working(6, pods * 2), pods * 10);
    }
}
