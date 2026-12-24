package ch47;

import java.util.*;

import static lab.Lab.*;

/** 연습문제 47: 도서관 40곳의 좌석 현황. 1초에 2,000번 물을 때 세 설계의 원본 조회를 세요. 시계는 계산으로 돌려요. */
public class LibraryQuiz {
    static final int LIBRARIES = 40, PER_SECOND = 2_000, SECONDS = 60; static final long FRESH = 5_000; static final double QUERY = 0.020;

    public static void main(String[] args) {
        for (int servers : new int[]{2, 20}) {
            var r = new Random(47); long[][] near = new long[servers][LIBRARIES]; for (long[] n : near) Arrays.fill(n, -FRESH);
            long[] shared = new long[LIBRARIES]; Arrays.fill(shared, -FRESH); int nearAsks = 0, sharedAsks = 0;
            for (int v = 0; v < PER_SECOND * SECONDS; v++) {
                long now = v * 1000L / PER_SECOND; int who = r.nextInt(servers), lib = r.nextInt(LIBRARIES);
                if (now - near[who][lib] >= FRESH) { near[who][lib] = now; nearAsks++; }
                if (now - shared[lib] >= FRESH) { shared[lib] = now; sharedAsks++; }
            }
            say("앱 서버 %d대", servers); show("원본만", PER_SECOND); show("서버 안 5초", nearAsks / (double) SECONDS); show("Redis 5초", sharedAsks / (double) SECONDS);
        }
    }
    static void show(String name, double perSecond) { say("   %s 원본 조회 1초에 %,7.1f번, 쓰는 연결 평균 %4.1f개", pad(name, 12), perSecond, perSecond * QUERY); }
}
