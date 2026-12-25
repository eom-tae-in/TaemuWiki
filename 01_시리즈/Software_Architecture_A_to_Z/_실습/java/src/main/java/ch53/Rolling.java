package ch53;

import static kit.Kit.*;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;

/** 앱 석 대를 10분 간격으로 바꿔 끼우는 동안, 새 단가를 "배포"로 켤 때와 "효력 시각"으로 켤 때. 계산이에요. */
public class Rolling {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    //#region byDeploy
    /** 새 코드가 올라간 앱은 300점, 아직인 앱은 200점. */
    static int byDeploy(boolean newCode, Instant returnedAt) {
        return newCode ? 300 : 200;
    }
    //#endregion
    //#region byTime
    /** 새 코드를 며칠 전에 미리 올려요. 언제부터인지는 반납 시각이 정해요. */
    static int byTime(boolean newCode, Instant returnedAt) {
        return returnedAt.isBefore(CUT) ? 200 : 300;
    }
    //#endregion
    /** 23:50, 00:00, 00:10에 한 대씩 바꿔요. 1분마다 한 건씩 차례로 석 대에 가요. */
    static void night(String name, BiFunction<Boolean, Instant, Integer> price, boolean early) {
        var seen = new TreeMap<String, Integer>(); int wrong = 0;
        for (int m = -20; m < 30; m++) { var at = CUT.plus(Duration.ofMinutes(m)); int app = Math.floorMod(m, 3); boolean fresh = early || m >= -10 + app * 10; int p = price.apply(fresh, at), right = m < 0 ? 200 : 300; if (p != right) { wrong++; seen.merge(m < 0 ? "자정 전 300점" : "자정 뒤 200점", 1, Integer::sum); } }
        row(new int[]{32, 12, 36}, name, wrong + "건", seen.isEmpty() ? "-" : seen.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).reduce((a, b) -> a + ", " + b).orElse(""));
    }
    public static void main(String[] args) { row(new int[]{32, 12, 36}, "새 단가를 켠 방법(반납 50건)", "틀린 단가", "모양"); night("한 대씩 배포하면서", Rolling::byDeploy, false); night("미리 배포하고 반납 시각으로", Rolling::byTime, true); }
}
