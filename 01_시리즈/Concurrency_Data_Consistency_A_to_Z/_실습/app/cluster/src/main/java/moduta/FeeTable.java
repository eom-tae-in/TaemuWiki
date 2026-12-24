package moduta;

import static moduta.Db.must;

import java.time.*;

/** 지시서의 판정 시각 표를 그대로 넣어 봐요. DB도 스케줄러도 필요 없어요. */
class FeeTable {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static Instant at(String time) { return LocalDateTime.parse("2026-05-18T" + time).atZone(SEOUL).toInstant(); }
    static final Instant STARTED = at("09:00:37");

    public static void main(String[] args) {
        System.out.println("판정 시각    아는 반납    구간  누적 요금");
        String[][] cases = {{"10:00:36", "", "0"}, {"10:00:37", "", "0"}, {"10:00:38", "", "1"}, {"10:10:37", "", "1"}, {"10:10:38", "", "2"}, {"10:31:00", "10:15:37", "2"}, {"10:31:00", "", "4"}};
        for (var c : cases) line(c[0], c[1], Integer.parseInt(c[2]));
        System.out.println("경계에서 100만 분의 1초");
        for (var c : new String[][]{{"10:00:37.000000", "", "0"}, {"10:00:37.000001", "", "1"}, {"10:10:37.000001", "", "2"}}) line(c[0], c[1], Integer.parseInt(c[2]));
        long cut = Duration.between(STARTED.plusSeconds(3600), at("10:00:37.000001")).toSeconds();
        System.out.println("  초를 먼저 잘라 버리면 초과 " + cut + "초, 그래서 0원이 돼요");
        try { FeeKt.blocks(FeeKt.RULE_1, STARTED, at("08:59:00"), at("10:31:00")); must(false, "거절해야 해요"); }
        catch (IllegalArgumentException e) { System.out.println("시작보다 이른 반납: " + e.getMessage()); }
    }
    static void line(String asOf, String returned, int expected) {
        int n = FeeKt.blocks(FeeKt.RULE_1, STARTED, returned.isEmpty() ? null : at(returned), at(asOf));
        System.out.printf("%-12s %-10s %3d  %4d원%n", asOf, returned.isEmpty() ? "모름" : returned, n, n * 200);
        must(n == expected, asOf);
    }
}
