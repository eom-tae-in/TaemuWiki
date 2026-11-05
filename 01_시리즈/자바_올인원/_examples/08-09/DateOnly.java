import java.time.*;

/** 날짜만 있는 값(생일)을 '순간'으로 저장하면 */
public class DateOnly {
    public static void main(String[] args) {
        LocalDate birthday = LocalDate.of(1999, 12, 31);
        // ❌ 자정 UTC 순간으로 저장 (자바스크립트 new Date("1999-12-31")도 UTC 자정이에요)
        Instant stored = birthday.atStartOfDay(ZoneOffset.UTC).toInstant();
        for (String z : new String[]{"Asia/Seoul", "Europe/London", "America/Los_Angeles"}) {
            System.out.printf("① 저장 %s → %-19s 사용자 화면: %s%n", stored, z, LocalDate.ofInstant(stored, ZoneId.of(z)));
        }
        // ✅ 날짜는 날짜로
        System.out.println("② LocalDate로 저장 → 어디서나 " + birthday + " (DB DATE, JSON \"1999-12-31\")");
    }
}
