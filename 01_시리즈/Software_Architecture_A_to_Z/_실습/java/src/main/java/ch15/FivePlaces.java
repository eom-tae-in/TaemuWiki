package ch15;

import static kit.Kit.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** "빌려주기" 하나에 다섯 자리가 모두 나와요. 저마다 아는 것이 달라요. */
public class FivePlaces {
    record RentalId(String tenant, String no) { }
    static final class Rental { final RentalId id; final String rider, bike; final Instant startedAt; private Rental(RentalId id, String rider, String bike, Instant at) { this.id = id; this.rider = rider; this.bike = bike; startedAt = at; } }

    //#region places
    /** 정책 객체: 바꿔 끼울 규칙. 하루에 몇 번까지인가요? */
    interface DailyLimit { boolean allows(int ridesToday); }

    /** 도메인 서비스: 어느 한 객체의 것이 아닌 판단. 저장도 시계도 몰라요. */
    record RentOut(DailyLimit limit) {
        Optional<String> whyNot(boolean riderOk, boolean bikeFit, int ridesToday) {
            if (!riderOk) return Optional.of("이용 자격이 멈춤");
            if (!bikeFit) return Optional.of("정비하는 중");
            if (!limit.allows(ridesToday)) return Optional.of("오늘은 끝");
            return Optional.empty();
        }
    }

    /** 팩터리: 처음부터 바른 대여를 만들어요. */
    static Rental start(RentalId id, String rider, String bike, Instant now) {
        if (rider.isBlank() || bike.isBlank())
            throw new IllegalArgumentException("빠진 칸");
        return new Rental(id, rider, bike, now);
    }

    /** 저장소: 대여를 통째로 넣고 꺼내요. 표가 몇 개인지는 숨겨요. */
    interface Rentals { void add(Rental r); int ridesToday(String rider); }
    //#endregion

    //#region usecase
    /** 애플리케이션 서비스: 차례만 알아요. 묻고, 판단시키고, 저장해요. */
    static String rent(Rentals rentals, RentOut rule, RentalId id, String rider,
                       String bike, boolean riderOk, boolean bikeFit, Instant now) {
        var no = rule.whyNot(riderOk, bikeFit, rentals.ridesToday(rider));
        if (no.isPresent()) return "거절: " + no.get();
        rentals.add(start(id, rider, bike, now));
        return "승인: " + id.no();
    }
    //#endregion

    public static void main(String[] args) {
        Map<RentalId, Rental> table = new HashMap<>();
        Rentals rentals = new Rentals() { public void add(Rental r) { table.put(r.id, r); } public int ridesToday(String rider) { return (int) table.values().stream().filter(r -> r.rider.equals(rider)).count(); } };
        var now = Instant.parse("2026-03-31T08:11:00Z"); var twice = new RentOut(n -> n < 2);
        say("첫 번째        %s", rent(rentals, twice, new RentalId("A", "R1"), "U1", "B17", true, true, now)); say("정비 중        %s", rent(rentals, twice, new RentalId("A", "R2"), "U1", "B18", true, false, now));
        say("두 번째        %s", rent(rentals, twice, new RentalId("A", "R3"), "U1", "B19", true, true, now)); say("세 번째        %s", rent(rentals, twice, new RentalId("A", "R4"), "U1", "B20", true, true, now));
        say("행사로 다섯 번  %s", rent(rentals, new RentOut(n -> n < 5), new RentalId("A", "R4"), "U1", "B20", true, true, now));
    }
}
