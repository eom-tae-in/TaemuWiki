import java.time.*;

/** 같은 순간을 여러 벽시계로 읽고, 하루의 길이가 늘 24시간인지 본다. */
public class Times {
    public static void main(String[] args) {
        Instant t = Instant.parse("2026-12-23T00:30:00Z");
        for (String z : new String[]{"UTC", "Asia/Seoul", "America/New_York"})
            System.out.println("[같은 순간] " + z + " → " + t.atZone(ZoneId.of(z)).toLocalDateTime());
        System.out.println("[숫자로] epoch 초 " + t.getEpochSecond() + ", 밀리초 " + t.toEpochMilli());

        ZoneId ny = ZoneId.of("America/New_York");
        for (LocalDate d : new LocalDate[]{LocalDate.of(2026, 3, 7), LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1)})
            System.out.println("[하루의 길이] 뉴욕 " + d + " → " + Duration.between(d.atStartOfDay(ny), d.plusDays(1).atStartOfDay(ny)).toHours() + "시간");
        System.out.println("[없는 시각] 뉴욕 2026-03-08 02:30 → " + LocalDateTime.of(2026, 3, 8, 2, 30).atZone(ny));

        long a = System.nanoTime(); long b = System.nanoTime();
        System.out.println("[경과 시간] nanoTime의 차이만 의미가 있음: 차이가 0 이상인가 " + (b - a >= 0));
    }
}
