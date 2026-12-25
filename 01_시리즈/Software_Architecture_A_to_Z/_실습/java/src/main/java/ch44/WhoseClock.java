package ch44;

import static kit.Kit.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** 정지 전에 허락받은 대여 다섯 건. 정지 뒤에 도는 정리 작업이 "정지 뒤 승인"을 찾아 취소해요. */
public class WhoseClock {
    /** at은 대여 서버의 시계, seenVersion은 지역이 허락하면서 알려 준 자기 상태의 번호예요. */
    record Rental(String id, Instant at, int seenVersion) { }
    static final Instant STOP = Instant.parse("2026-04-10T01:00:00Z"); static final int STOP_VERSION = 8;

    //#region late
    static boolean lateByClock(Rental r) { return !r.at().isBefore(STOP); }
    static boolean lateByVersion(Rental r) {
        return r.seenVersion() >= STOP_VERSION;
    }
    //#endregion

    public static void main(String[] args) {
        int[] w = {32, 24}; row(w, "대여 서버의 시계", "시각으로 견줌", "지역이 준 번호로 견줌");
        for (int ahead : new int[]{0, 1, 3}) {
            var five = List.of(1, 2, 3, 4, 5).stream().map(s -> new Rental("R" + s, STOP.minusSeconds(s).plus(Duration.ofSeconds(ahead)), 7)).toList();
            row(w, ahead == 0 ? "지역 서버와 같음" : ahead + "초 빠름", "잘못 취소 " + five.stream().filter(WhoseClock::lateByClock).count() + "건", "잘못 취소 " + five.stream().filter(WhoseClock::lateByVersion).count() + "건");
        }
        say("\n다섯 건은 모두 정지 1~5초 전에 허락받았어요.");
    }
}
