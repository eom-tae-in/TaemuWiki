package ch35;

import static kit.Kit.*;

import java.time.Instant;
import kit.Ride;
import ride.rental.RentalReturned;
import ride.rewards.domain.ReturnPolicy;

/** 3월 31일 밤의 반납이 전달이 밀려 4월 3일에 처음 도착해요. 어느 시각으로 점수를 정할까요? */
public class LateArrival {
    public static void main(String[] args) {
        var arrived = Instant.parse("2026-04-03T01:00:00Z"); var policy = new ReturnPolicy();
        try (var ride = new Ride()) {
            var e = new RentalReturned("A", "E1", "R1", "U1", "B17", Ride.BEFORE);
            //#region both
            var byArrival = policy.quote(arrived);          // 받은 때로 정하면
            var byReturn = policy.quote(e.returnedAt());    // 반납한 때로 정하면
            //#endregion
            int[] w = {18, 28, 10, 10}; row(w, "기준", "시각", "정책", "점수");
            row(w, "받은 때", arrived, byArrival.version(), byArrival.points() + "점"); row(w, "반납한 때", e.returnedAt(), byReturn.version(), byReturn.points() + "점");
            say(""); say("[기준 코드가 원장에 남긴 것]"); ride.credits.post(e);
            say("  " + ride.rewards.queryForObject("SELECT policy_version || ', ' || points || '점' FROM reward_ledger", String.class));
            ride.credits.post(e); say("  한 번 더 도착한 뒤 잔액 %,d점".formatted(ride.balance("A")));
        }
    }
}
