import java.util.*;

/** 이진 탐색을 불변식으로 만들고, 작은 입력을 모두 넣어 확인해요. */
public class Search {
    // region lower
    /** a는 오름차순. x 이상인 첫 자리를 돌려줘요. 모두 x보다 작으면 a.length예요. */
    static int lowerBound(int[] a, int x) {
        int lo = 0, hi = a.length;              // 답은 언제나 [lo, hi] 안에 있어요
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;       // lo <= mid < hi
            if (a[mid] < x) lo = mid + 1;       // mid와 그 왼쪽은 모두 x보다 작아요
            // mid는 x 이상이라 답은 mid거나 그 왼쪽이에요
            else hi = mid;
        }
        return lo;                              // lo == hi, 남은 자리가 하나예요
    }
    // endregion

    // region wrong
    /** 틀린 버전. 마지막에 남은 한 칸을 검사하지 않아요. */
    static int wrong(int[] a, int x) {
        int lo = 0, hi = a.length - 1;
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            if (a[mid] < x) lo = mid + 1; else hi = mid;
        }
        // 모두 x보다 작을 때 a.length여야 하는데 마지막 칸을 줘요
        return lo;
    }
    // endregion

    static int slow(int[] a, int x) {           // 정답지. 앞에서부터 봐요
        for (int i = 0; i < a.length; i++) if (a[i] >= x) return i;
        return a.length;
    }

    interface F { int apply(int[] a, int x); }

    /** 길이 0~6, 값 0~4인 정렬된 배열을 모두 만들어 견줘요. */
    static String checkAll(F f) {
        int cases = 0;
        for (int len = 0; len <= 6; len++) {
            int[] a = new int[len];
            while (true) {
                for (int x = -1; x <= 5; x++) {
                    cases++;
                    int got;
                    try { got = f.apply(a, x); } catch (RuntimeException e) { return cases + "번째에서 예외 " + e.getClass().getSimpleName() + " a=" + Arrays.toString(a) + " x=" + x; }
                    if (got != slow(a, x)) return cases + "번째에서 틀림. a=" + Arrays.toString(a) + ", x=" + x + ", 나온 답 " + got + ", 맞는 답 " + slow(a, x);
                }
                int i = len - 1;                                   // 다음 오름차순 배열
                while (i >= 0 && a[i] == 4) i--;
                if (i < 0) break;
                int v = a[i] + 1;
                for (int j = i; j < len; j++) a[j] = v;
            }
        }
        return cases + "가지 모두 맞음";
    }

    public static void main(String[] args) {
        int[] a = {2, 5, 5, 8, 12, 20};
        int x = 8, lo = 0, hi = a.length;
        System.out.println("a = " + Arrays.toString(a) + ", " + x + " 이상인 첫 자리 찾기");
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            System.out.printf("  lo=%d hi=%d mid=%d a[mid]=%-2d → %s%n", lo, hi, mid, a[mid], a[mid] < x ? "왼쪽 버림, lo=" + (mid + 1) : "오른쪽 버림, hi=" + mid);
            if (a[mid] < x) lo = mid + 1; else hi = mid;
        }
        System.out.println("  답 " + lo);
        System.out.println("\n작은 입력 전부 검사");
        System.out.println("  lowerBound: " + checkAll(Search::lowerBound));
        System.out.println("  wrong     : " + checkAll(Search::wrong));
        int big1 = 1_500_000_000, big2 = 2_000_000_000;
        System.out.println("\n가운데 계산. lo=1,500,000,000 hi=2,000,000,000");
        System.out.println("  (lo + hi) / 2      = " + (big1 + big2) / 2);
        System.out.println("  lo + (hi - lo) / 2 = " + (big1 + (big2 - big1) / 2));
    }
}
