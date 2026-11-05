import java.time.*;

/** 저장 전략: 지나간 순간 vs 미래의 약속 */
public class Storage {
    public static void main(String[] args) {
        // 2022년 여름, 멕시코시티 고객이 "2023-07-01 09:00 상담"을 예약했다.
        // 그때 서버의 tzdata는 "2023년에도 여름엔 서머타임(-05:00)"이라고 믿었다.
        LocalDateTime wanted = LocalDateTime.of(2023, 7, 1, 9, 0);
        ZoneId mx = ZoneId.of("America/Mexico_City");
        ZoneOffset oldRuleOffset = ZoneOffset.ofHours(-5);         // 낡은 규칙이 계산했을 오프셋

        Instant savedAsInstant = wanted.atOffset(oldRuleOffset).toInstant();   // A: 예약 시점에 순간으로 바꿔 저장
        String savedAsLocalAndZone = wanted + " " + mx;                        // B: 벽시계 + 시간대 ID로 저장

        // 2022년 10월 멕시코가 서머타임을 폐지했고, 서버의 tzdata도 업데이트됐다(지금 JDK).
        System.out.println("① 현재 규칙의 2023-07-01 멕시코시티 오프셋 = " + mx.getRules().getOffset(wanted));
        System.out.println("② A(순간으로 저장) 를 지금 표시 → " + savedAsInstant.atZone(mx).toLocalDateTime() + "  ✗ 고객은 09:00을 원했음");
        System.out.println("③ B(벽시계+시간대) 를 지금 계산 → " + wanted.atZone(mx) + "  ✓ 09:00 그대로, 순간은 " + wanted.atZone(mx).toInstant());
        System.out.println("   (저장 문자열: " + savedAsLocalAndZone + ")");
    }
}
