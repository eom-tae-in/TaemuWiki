package ch34;

import static kit.Kit.*;

import java.util.Optional;
import kit.Ride;
import ride.delivery.Relay;
import ride.rental.PendingReturns;
import ride.rental.RentalReturned;
import ride.rewards.Credits;

/** 기준 코드에서 보상 장애와 확인 유실을 따로 만들어요. 보낼 일의 표시는 둘 다 "미확인"이에요. */
public class TwoFailures {
    //#region broken
    /** 보상이 저장하기 전에 멈춤. */
    static final Credits DOWN = e -> {
        throw new IllegalStateException("보상 장애");
    };

    /** 보상은 끝났는데 확인을 못 적음. */
    record LostAck(PendingReturns real) implements PendingReturns {
        public Optional<RentalReturned> find(String t, String id) {
            return real.find(t, id);
        }
        public void acknowledge(String t, String id) {
            throw new IllegalStateException("확인 유실");
        }
    }
    //#endregion
    public static void main(String[] args) {
        try (var ride = new Ride()) {
            int[] w = {16, 14, 10, 12, 18, 12}; row(w, "사고", "보낼 일", "원장", "A의 잔액", "다시 보낸 결과", "그 뒤 잔액");
            for (boolean down : new boolean[]{true, false}) {
                ride.reset(); ride.returns.close("A", "R1", "E1", Ride.BEFORE);
                attempt(() -> (down ? new Relay(ride.pending, DOWN) : new Relay(new LostAck(ride.pending), ride.credits)).deliver("A", "E1"));
                String mark = ride.waiting("A") == 1 ? "미확인" : "확인됨", rows = ride.count(ride.rewards, "reward_ledger") + "줄"; int bal = ride.balance("A");
                row(w, down ? "보상 장애" : "확인 유실", mark, rows, "%,d점".formatted(bal), ride.relay.deliver("A", "E1").get(), "%,d점".formatted(ride.balance("A")));
            }
        }
    }
}
