import java.util.*;

/** 복제본 N개 중 W개에 쓰고 R개를 읽을 때, 읽은 것 중에 최신 값이 하나도 없는 경우를 모두 세어 봐요. */
public class Quorum {
    public static void main(String[] args) {
        for (int[] c : new int[][] {{3, 1, 1}, {3, 2, 1}, {3, 2, 2}, {3, 3, 1}, {5, 3, 3}, {5, 2, 3}}) {
            int n = c[0], w = c[1], r = c[2], all = 0, stale = 0;
            for (int ws = 0; ws < 1 << n; ws++) if (Integer.bitCount(ws) == w)
                for (int rs = 0; rs < 1 << n; rs++) if (Integer.bitCount(rs) == r) { all++; if ((ws & rs) == 0) stale++; }
            System.out.printf("N=%d W=%d R=%d  W+R %s N  옛 값만 읽는 조합 %3d / %3d  쓰기는 %d대, 읽기는 %d대가 죽어도 가능%n",
                n, w, r, w + r > n ? "> " : "<=", stale, all, n - w, n - r);
        }
    }
}
