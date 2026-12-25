package ride.rewards;

import java.util.List;
import java.util.Optional;

/** 이용자에게 보여 줄 적립. 잔액이 불완전하면 숫자 대신 "확인 중"이라고 말해요. */
public interface MyRewards {
    record Item(String rental, String purpose, String policy, int points) { }
    record Statement(boolean complete, Integer balance, List<Item> items) { }

    Statement of(String tenant, String rider);
    Optional<Item> paidFor(String tenant, String rental);
}
