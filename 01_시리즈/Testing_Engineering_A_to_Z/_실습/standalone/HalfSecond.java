import java.time.Duration;

/** 소수 초를 초로 바꾸는 방법에 따라 요금이 달라져요. java HalfSecond.java */
public class HalfSecond {
    static long fee(long over) { return over == 0 ? 0 : 200 * (1 + (over - 1) / 600); }

    public static void main(String[] args) {
        for (long millis : new long[]{0, 500, 600_000, 600_500, 601_000}) {
            Duration over = Duration.ofMillis(millis);
            // #region cut
            long cut = over.toSeconds();                               // 소수 초를 버려요
            long up = over.toSeconds() + (over.toMillisPart() > 0 ? 1 : 0);   // 올려요
            // #endregion
            System.out.printf("%.1f초 | 버리면 %d초 %d원 | 올리면 %d초 %d원%n",
                    millis / 1000.0, cut, fee(cut), up, fee(up));
        }
    }
}
