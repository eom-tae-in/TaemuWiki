package ch52;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 10년 된 코드라고 생각하세요. 까닭을 아는 사람은 모두 떠났어요. 실제 회사의 코드가 아니에요. */
public class OldReturns {
    public record Ride(String bike, int min, Instant at, int cnt, String memo) { }

    /** 서버의 시계는 UTC예요. */
    public static int calc(Ride r) { return calc(r.bike(), r.min(), LocalDateTime.ofInstant(r.at(), ZoneOffset.UTC), r.cnt(), r.memo()); }

    //#region old
    static int calc(String bike, int min, LocalDateTime t, int cnt,
                    String memo) {
        int p = 200;
        if (t.getMonthValue() >= 4) p = 300;
        if (min < 3) p = 0;
        if (cnt >= 10) p = 0;                 // #1182
        if (bike.startsWith("E")) p = 0;
        if (memo != null && memo.contains("비")) p = p + 100;
        return p;
    }
    //#endregion
}
