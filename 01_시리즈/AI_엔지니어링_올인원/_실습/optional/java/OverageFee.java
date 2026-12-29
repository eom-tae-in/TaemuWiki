// 7장: domain.py와 tools.py의 핵심을 Java로 옮긴 대응 예예요. 실행: java optional/java/OverageFee.java
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class OverageFee {
    /** 요청 DTO: 만들어지는 순간 형식을 검사해요. Spring에서는 @Valid와 Bean Validation이 맡아요. */
    record FindStation(String origin, int maxWalkM, int minBikes) {
        FindStation {
            if (!"GARAM_EXIT_2".equals(origin)) throw new IllegalArgumentException("알 수 없는 출발점");
            if (maxWalkM < 1 || maxWalkM > 2000) throw new IllegalArgumentException("거리 범위 오류");
            if (minBikes < 1 || minBikes > 10) throw new IllegalArgumentException("대수 범위 오류");
        }
    }

    record Station(String id, int walkM, int bikes, OffsetDateTime observedAt) {}

    /** 서비스 메서드: 시간을 Clock으로 주입받아 시험에서 고정할 수 있어요. */
    static Optional<Station> pick(List<Station> rows, FindStation q, Clock clock) {
        Instant now = clock.instant();
        return rows.stream()
                .filter(s -> s.walkM() <= q.maxWalkM() && s.bikes() >= q.minBikes())
                .filter(s -> {
                    Duration age = Duration.between(s.observedAt().toInstant(), now);
                    return !age.isNegative() && age.compareTo(Duration.ofSeconds(120)) <= 0;
                })
                .min(Comparator.comparingInt(Station::walkM).thenComparing(Station::id));
    }

    static int overageFee(int rideMinutes, int passMinutes, int unitMinutes, int unitFeeKrw) {
        if (rideMinutes < 0) throw new IllegalArgumentException("이용 시간은 0 이상이어야 해요");
        int over = Math.max(0, rideMinutes - passMinutes);
        return Math.ceilDiv(over, unitMinutes) * unitFeeKrw;
    }

    static Station row(String id, int walk, int bikes, String time) {
        return new Station(id, walk, bikes, OffsetDateTime.parse("2026-05-18T" + time + "+09:00"));
    }

    public static void main(String[] args) {
        Clock fixed = Clock.fixed(Instant.parse("2026-05-18T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        List<Station> cityA = List.of(row("S01", 80, 4, "08:56:30"), row("S02", 120, 1, "08:59:50"),
                row("S03", 180, 2, "08:59:20"), row("S04", 240, 5, "08:59:55"));
        Station best = pick(cityA, new FindStation("GARAM_EXIT_2", 500, 2), fixed).orElseThrow();
        System.out.println(best.id() + " " + best.walkM() + "m " + overageFee(75, 60, 10, 200) + "원");
        for (int m : new int[] {60, 61, 70, 71, 75}) System.out.print(overageFee(m, 60, 10, 200) + " ");
        System.out.println();
    }
}
