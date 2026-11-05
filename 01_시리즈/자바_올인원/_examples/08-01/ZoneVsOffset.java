import java.time.*;
import java.time.zone.*;
import java.util.*;

/** 오프셋은 숫자, 시간대는 규칙의 역사 */
public class ZoneVsOffset {
    public static void main(String[] args) {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        ZoneRules rules = seoul.getRules();

        // ① 시간대 DB 버전과 개수
        System.out.println("① tzdb 버전 = " + ZoneRulesProvider.getVersions("Asia/Seoul").lastKey()
                + ", 시간대 ID 개수 = " + ZoneId.getAvailableZoneIds().size());

        // ② 서울의 오프셋은 역사적으로 계속 바뀌었다
        System.out.println("② Asia/Seoul 오프셋 변화");
        for (ZoneOffsetTransition tr : rules.getTransitions()) {
            System.out.printf("   %s  %s → %s%n", tr.getDateTimeBefore().toLocalDate(),
                    tr.getOffsetBefore(), tr.getOffsetAfter());
        }
        System.out.println("   이후 고정 규칙 수 = " + rules.getTransitionRules().size()
                + ", 지금 서머타임? " + rules.isDaylightSavings(Instant.parse("2026-07-01T00:00:00Z")));

        // ③ 같은 오프셋 +09:00 이라도 시간대는 다르다
        System.out.println("③ 2026-07-01 기준: 서울 " + rules.getOffset(Instant.parse("2026-07-01T00:00:00Z"))
                + ", 도쿄 " + ZoneId.of("Asia/Tokyo").getRules().getOffset(Instant.parse("2026-07-01T00:00:00Z"))
                + ", 1988-07-01 서울 " + rules.getOffset(Instant.parse("1988-07-01T00:00:00Z"))
                + ", 1988-07-01 도쿄 " + ZoneId.of("Asia/Tokyo").getRules().getOffset(Instant.parse("1988-07-01T00:00:00Z")));

        // ④ 약어는 시간대가 아니다
        try { ZoneId.of("KST"); } catch (DateTimeException e) { System.out.println("④ ZoneId.of(\"KST\") → " + e.getMessage()); }
        System.out.println("   ZoneId.SHORT_IDS에 KST? " + ZoneId.SHORT_IDS.containsKey("KST")
                + ", EST = " + ZoneId.SHORT_IDS.get("EST") + ", PST = " + ZoneId.SHORT_IDS.get("PST"));
        System.out.println("   레거시 TimeZone.getTimeZone(\"KST\") = " + TimeZone.getTimeZone("KST").getID() + "  ← 조용히 GMT!");

        // ⑤ 규칙은 정부가 바꾼다: 멕시코시티는 2022년 가을을 마지막으로 서머타임 폐지
        ZoneRules mx = ZoneId.of("America/Mexico_City").getRules();
        List<ZoneOffsetTransition> mt = mx.getTransitions();
        System.out.println("⑤ 멕시코시티 마지막 전환 = " + mt.get(mt.size() - 1).getDateTimeBefore()
                + ", 이후 규칙 수 = " + mx.getTransitionRules().size()
                + ", 여름 오프셋 2022 = " + mx.getOffset(Instant.parse("2022-07-01T12:00:00Z"))
                + " / 2023 = " + mx.getOffset(Instant.parse("2023-07-01T12:00:00Z")));
    }
}
