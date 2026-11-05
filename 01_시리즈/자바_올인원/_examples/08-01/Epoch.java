import java.time.*;

/** 에포크와 "같은 순간, 다른 벽시계" */
public class Epoch {
    public static void main(String[] args) {
        // ① 에포크: 모든 컴퓨터 시간의 기준점
        System.out.println("① Instant.EPOCH = " + Instant.EPOCH);
        Instant t = Instant.parse("2026-10-23T07:30:00Z");
        System.out.println("   " + t + " = 에포크부터 " + t.getEpochSecond() + "초 (" + t.toEpochMilli() + " ms)");

        // ② 같은 순간을 여러 도시의 벽시계로
        System.out.println("② 같은 순간 " + t + " 을 각 도시 벽시계로 보면");
        for (String z : new String[]{"UTC", "Europe/London", "Asia/Seoul", "America/New_York",
                                     "Asia/Kolkata", "Asia/Kathmandu", "Pacific/Kiritimati"}) {
            ZonedDateTime zdt = t.atZone(ZoneId.of(z));
            System.out.printf("   %-19s %s  (오프셋 %s)%n", z, zdt.toLocalDateTime(), zdt.getOffset());
        }

        // ③ 32비트 초 카운터의 한계(2038년 문제)와 자바의 long
        System.out.println("③ int 최대 초 = " + Instant.ofEpochSecond(Integer.MAX_VALUE));
        System.out.println("   int로 1초 더 → " + Instant.ofEpochSecond(Integer.MAX_VALUE + 1)); // 오버플로
        System.out.println("   Instant.MAX = " + Instant.MAX);
        System.out.println("   Instant.MIN = " + Instant.MIN);
    }
}
