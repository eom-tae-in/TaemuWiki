package ch00;

import static kit.Kit.*;

import kit.Ride;

/** 기준 코드를 그대로 켜서 반납 직후와 처리한 뒤를 견줘요. */
public class TwoBalances {
    public static void main(String[] args) {
        try (var ride = new Ride()) {
            int[] w = {20, 12, 14};
            row(w, "보는 때", "A의 잔액", "안 보낸 일");
            row(w, "반납하기 전", ride.balance("A"), ride.waiting("A") + "건");
            ride.returns.close("A", "R1", "E1", Ride.BEFORE);
            row(w, "반납한 직후", ride.balance("A"), ride.waiting("A") + "건");
            ride.relay.deliver("A", "E1");
            row(w, "처리한 뒤", ride.balance("A"), ride.waiting("A") + "건");
        }
    }
}
