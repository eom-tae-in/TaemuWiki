import java.time.*;

/** 같은 순간, 세 가지 표현 */
public class Three {
    public static void main(String[] args) {
        Instant i = Instant.parse("2026-10-23T07:30:00Z");
        OffsetDateTime odt = i.atOffset(ZoneOffset.ofHours(9));
        ZonedDateTime zdt = i.atZone(ZoneId.of("Asia/Seoul"));
        System.out.println("① Instant        " + i);
        System.out.println("   OffsetDateTime " + odt);
        System.out.println("   ZonedDateTime  " + zdt);

        // ② 서로 바꾸기
        System.out.println("② zdt.toInstant() " + zdt.toInstant() + ", zdt.toOffsetDateTime() " + zdt.toOffsetDateTime()
                + ", odt.atZoneSameInstant(뉴욕) " + odt.atZoneSameInstant(ZoneId.of("America/New_York")));

        // ③ 시간대 바꾸기: 같은 순간 유지 vs 같은 벽시계 유지
        System.out.println("③ withZoneSameInstant(뉴욕) " + zdt.withZoneSameInstant(ZoneId.of("America/New_York"))
                + "\n   withZoneSameLocal(뉴욕)   " + zdt.withZoneSameLocal(ZoneId.of("America/New_York"))
                + "  ← 13시간 다른 순간!");

        // ④ equals vs isEqual
        ZonedDateTime utc = i.atZone(ZoneOffset.UTC);
        System.out.println("④ 서울 zdt.equals(UTC zdt) = " + zdt.equals(utc) + ", isEqual = " + zdt.isEqual(utc)
                + ", compareTo = " + zdt.compareTo(utc) + ", toInstant 비교 = " + zdt.toInstant().equals(utc.toInstant()));

        // ⑤ Instant에는 사람의 단위가 없다
        System.out.println("⑤ Instant + 1일 = " + i.plus(Duration.ofDays(1)) + ", 원래 순간의 epochMilli = " + i.toEpochMilli());
        try { i.plus(Period.ofMonths(1)); } catch (DateTimeException e) { System.out.println("   Instant + 1개월 → " + e.getMessage()); }
        try { i.getLong(java.time.temporal.ChronoField.YEAR); } catch (DateTimeException e) { System.out.println("   Instant의 연도? → " + e.getMessage()); }
    }
}
