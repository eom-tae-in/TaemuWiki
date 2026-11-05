import java.sql.Timestamp;
import java.time.*;
import java.util.*;

/** 레거시 타입과 java.time 사이의 다리 (자바 8+) */
public class Bridge {
    public static void main(String[] args) {
        Date legacy = new Date(1792740600000L);

        // ① Date ↔ Instant (둘 다 '순간')
        Instant i = legacy.toInstant();
        System.out.println("① Date → Instant: " + i + ", 되돌리기 equals: " + Date.from(i).equals(legacy));

        // ② Calendar ↔ ZonedDateTime (둘 다 '순간 + 시간대')
        GregorianCalendar gc = new GregorianCalendar(TimeZone.getTimeZone("Asia/Seoul"));
        gc.setTime(legacy);
        ZonedDateTime z = gc.toZonedDateTime();
        System.out.println("② GregorianCalendar → " + z + ", 되돌리기 " + GregorianCalendar.from(z).getTimeZone().getID());

        // ③ TimeZone ↔ ZoneId
        System.out.println("③ TimeZone → ZoneId: " + TimeZone.getTimeZone("America/New_York").toZoneId()
                + ", ZoneId → TimeZone: " + TimeZone.getTimeZone(ZoneId.of("Asia/Seoul")).getID());

        // ④ java.sql 타입: JDBC 레거시
        Timestamp ts = Timestamp.from(i);
        java.sql.Date sqlDate = java.sql.Date.valueOf(LocalDate.of(2026, 10, 23));
        System.out.println("④ Timestamp → Instant " + ts.toInstant() + ", → LocalDateTime(기본 시간대) " + ts.toLocalDateTime()
                + ", sql.Date → LocalDate " + sqlDate.toLocalDate());

        // ⑤ Timestamp는 Date를 상속했지만 equals가 대칭이 아니다
        Timestamp ts2 = new Timestamp(legacy.getTime());
        System.out.println("⑤ legacy.equals(ts) = " + legacy.equals(ts2) + ", ts.equals(legacy) = " + ts2.equals(legacy)
                + "  ← equals 계약 위반(04-17)");
    }
}
