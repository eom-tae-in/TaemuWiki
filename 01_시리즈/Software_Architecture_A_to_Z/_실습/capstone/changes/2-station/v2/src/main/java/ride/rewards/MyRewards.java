package ride.rewards;

import java.util.List;
import java.util.Optional;

/** 이용자에게 보여 줄 적립. 잔액이 불완전하면 숫자 대신 "확인 중"이라고 말해요. */
public interface MyRewards {
    record Item(String rental, String purpose, String policy, int points) { }
    record Statement(boolean complete, Integer balance, List<Item> items) { }

    enum Unpaid { NOT_ELIGIBLE, NEEDS_STATION }
    record Decision(String rental, Unpaid why, String policy) { }

    Statement of(String tenant, String rider);
    Optional<Item> paidFor(String tenant, String rental);
    /** 주지 않기로 했거나 아직 정할 수 없는 반납. 둘은 다른 말이에요. */
    Optional<Decision> unpaidFor(String tenant, String rental);
    List<Decision> needStation(String tenant);
}
