package ch35;

import static kit.Kit.*;

import java.time.Instant;
import kit.Ride;
import ride.rental.RentalReturned;

/** 기준 코드의 보상에 다섯 번 보내요. 받은 기록과 원장은 저마다 다른 것을 세요. */
public class FiveArrivals {
    static RentalReturned fact(String t, String e, String rider, Instant at) { return new RentalReturned(t, e, "R1", rider, "B17", at); }
    public static void main(String[] args) {
        try (var ride = new Ride()) {
            int[] w = {28, 22, 11, 6, 7, 7}; row(w, "보낸 것", "보상의 답", "받은 기록", "원장", "A", "B");
            var in = new Object[][]{{"A의 E1, 자정 직전", fact("A", "E1", "U1", Ride.BEFORE)}, {"A의 E1을 한 번 더", fact("A", "E1", "U1", Ride.BEFORE)}, {"A의 E2, 같은 반납", fact("A", "E2", "U1", Ride.BEFORE)},
                    {"A의 E3, 받을 사람이 U9", fact("A", "E3", "U9", Ride.BEFORE)}, {"B의 E1, 정각", fact("B", "E1", "U1", Ride.CUT)}, {"A의 E1, 받을 사람이 U9", fact("A", "E1", "U9", Ride.BEFORE)}};
            for (var i : in) {
                String got = attempt(() -> ride.credits.post((RentalReturned) i[1]));
                row(w, i[0], got.startsWith("실패") ? "거절: 내용이 다름" : got, ride.count(ride.rewards, "inbox") + "줄", ride.count(ride.rewards, "reward_ledger") + "줄", "%,d".formatted(ride.balance("A")), "%,d".formatted(ride.balance("B")));
            }
        }
    }
}
