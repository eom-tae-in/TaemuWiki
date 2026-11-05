import java.time.*;

/** 서머타임 위에서의 계산: ZonedDateTime은 규칙을 따르고, OffsetDateTime은 모른다 */
public class DstMath {
    public static void main(String[] args) {
        ZoneId ny = ZoneId.of("America/New_York");
        ZonedDateTime sat = ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, ny);       // 서머타임 시작 전날 정오

        // ① 하루 더하기 vs 24시간 더하기
        System.out.println("① 시작 " + sat);
        System.out.println("   plusDays(1)   = " + sat.plusDays(1) + "   ← 벽시계 기준(정오 유지)");
        System.out.println("   plusHours(24) = " + sat.plusHours(24) + "   ← 타임라인 기준(24시간)");
        System.out.println("   두 결과의 차이 = " + Duration.between(sat.plusDays(1), sat.plusHours(24)));

        // ② OffsetDateTime은 규칙이 없어서 오프셋이 그대로
        OffsetDateTime odt = sat.toOffsetDateTime();
        System.out.println("② OffsetDateTime.plusDays(1) = " + odt.plusDays(1) + "  → 뉴욕 벽시계로는 "
                + odt.plusDays(1).atZoneSameInstant(ny).toLocalTime() + " (정오가 아님)");

        // ③ gap: 없는 시각
        LocalDateTime gapTime = LocalDateTime.of(2026, 3, 8, 2, 30);
        System.out.println("③ of(02:30)        = " + ZonedDateTime.of(gapTime, ny));
        try { ZonedDateTime.ofStrict(gapTime, ZoneOffset.ofHours(-5), ny); }
        catch (DateTimeException e) { System.out.println("   ofStrict(02:30)  → " + e.getMessage()); }

        // ④ overlap: 두 번 오는 시각
        LocalDateTime twice = LocalDateTime.of(2026, 11, 1, 1, 30);
        ZonedDateTime early = ZonedDateTime.of(twice, ny);
        System.out.println("④ of(01:30)        = " + early + ", 나중 = " + early.withLaterOffsetAtOverlap()
                + ", 선호 오프셋 지정 = " + ZonedDateTime.ofLocal(twice, ny, ZoneOffset.ofHours(-5)));

        // ⑤ 겹침 구간을 시간 단위로 지나가기
        ZonedDateTime t = ZonedDateTime.of(2026, 11, 1, 0, 30, 0, 0, ny);
        StringBuilder sb = new StringBuilder();
        for (int h = 0; h < 4; h++) sb.append(t.plusHours(h).toLocalTime()).append(t.plusHours(h).getOffset()).append("  ");
        System.out.println("⑤ 00:30부터 1시간씩: " + sb);
    }
}
