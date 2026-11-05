import java.time.*;

/** ZoneId의 두 얼굴: ZoneRegion과 ZoneOffset, 그리고 "UTC"의 여러 이름 */
public class Zones {
    public static void main(String[] args) {
        for (String id : new String[]{"Asia/Seoul", "+09:00", "UTC", "Z", "UTC+09:00", "GMT"}) {
            ZoneId z = ZoneId.of(id);
            System.out.printf("① ZoneId.of(%-12s → %-10s 클래스 %-10s normalized %s%n", "\"" + id + "\")", z, z.getClass().getSimpleName(), z.normalized());
        }
        Instant i = Instant.parse("2026-10-23T07:30:00Z");
        ZonedDateTime a = i.atZone(ZoneId.of("UTC")), b = i.atZone(ZoneOffset.UTC);
        System.out.println("② " + a + " vs " + b + " → equals " + a.equals(b) + ", isEqual " + a.isEqual(b));

        // ③ 문자열에서 읽으면 시간대 ID가 남는가?
        System.out.println("③ parse(\"…+09:00\").getZone() = " + ZonedDateTime.parse("2026-10-23T16:30+09:00").getZone()
                + ", parse(\"…+09:00[Asia/Seoul]\").getZone() = " + ZonedDateTime.parse("2026-10-23T16:30+09:00[Asia/Seoul]").getZone());
        // ④ 오프셋과 시간대가 모순되면? (2026-07-01 서울은 +09:00인데 +10:00으로 적힘)
        System.out.println("④ parse(\"2026-07-01T09:00+10:00[Asia/Seoul]\") = " + ZonedDateTime.parse("2026-07-01T09:00+10:00[Asia/Seoul]"));
    }
}
