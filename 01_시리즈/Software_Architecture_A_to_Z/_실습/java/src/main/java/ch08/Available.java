package ch08;

import static kit.Kit.*;

import java.time.Instant;

/** "이용 가능"을 셋으로 나눠 저마다 답하게 해요. */
public class Available {
    enum Region { OPEN, PAUSED, UNKNOWN }
    enum Bike { PARKED, RENTED, REPAIR }
    enum Rider { OK, SUSPENDED }

    //#region words
    /** 지도의 말: 언제, 몇 번째 관측으로 본 것인지까지가 답이에요. */
    record Seen(String bike, String look, Instant asOf, long version) { }

    /** 대여의 말: 됐으면 확보한 번호, 안 됐으면 까닭과 이용자가 할 일. */
    sealed interface Decision {
        record Approved(String rentalId) implements Decision { }
        record Refused(String why, String whatNow) implements Decision { }
    }

    //#endregion

    static Decision no(String why, String whatNow) { return new Decision.Refused(why, whatNow); }

    //#region approve
    static Decision approve(Region region, Bike bike, Rider rider) {
        if (rider == Rider.SUSPENDED) return no("이용 자격이 멈춤", "고객센터에 문의");
        return switch (region) {
            case PAUSED -> no("지역이 운영을 멈춤", "내일 다시");
            case UNKNOWN -> no("지역 상태를 모름", "잠시 뒤 다시");
            case OPEN -> switch (bike) {
                case PARKED -> new Decision.Approved("R1");
                case RENTED -> no("방금 남이 빌림", "옆 자전거 고르기");
                case REPAIR -> no("정비하는 중", "옆 자전거 고르기");
            };
        };
    }
    //#endregion

    public static void main(String[] args) {
        var seen = new Seen("A의 B17", "대여 가능으로 보였음", Instant.parse("2026-03-31T08:10:00Z"), 41);
        say("지도가 가진 사실: %s, %s, 기준 %s, 관측 %d번째", seen.bike(), seen.look(), "08:10", seen.version());
        int[] w = {20, 26, 18};
        row(w, "08:11에 실제로는", "대여의 답", "이용자가 할 일", "boolean 하나면");
        Object[][] now = {{"세워져 있음", Region.OPEN, Bike.PARKED, Rider.OK}, {"30초 전에 빌려 감", Region.OPEN, Bike.RENTED, Rider.OK},
                {"정비 기사가 가져감", Region.OPEN, Bike.REPAIR, Rider.OK}, {"지역이 멈춤", Region.PAUSED, Bike.PARKED, Rider.OK},
                {"지역 상태를 못 받음", Region.UNKNOWN, Bike.PARKED, Rider.OK}, {"이용자가 정지됨", Region.OPEN, Bike.PARKED, Rider.SUSPENDED}};
        for (var n : now) {
            var d = approve((Region) n[1], (Bike) n[2], (Rider) n[3]);
            boolean ok = n[1] == Region.OPEN && n[2] == Bike.PARKED && n[3] == Rider.OK;
            if (d instanceof Decision.Refused r) row(w, n[0], "거절: " + r.why(), r.whatNow(), ok);
            else row(w, n[0], "승인: " + ((Decision.Approved) d).rentalId() + " 확보", "타러 가기", ok);
        }
    }
}
