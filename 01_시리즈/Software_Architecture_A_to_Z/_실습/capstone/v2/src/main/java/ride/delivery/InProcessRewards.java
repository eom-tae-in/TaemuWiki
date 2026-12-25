package ride.delivery;

import org.springframework.stereotype.Component;
import ride.rental.RentalReturned;
import ride.rewards.Credits;

/** 같은 프로그램 안의 보상을 메서드로 불러요. */
@Component("inProcessRewards")
public record InProcessRewards(Credits credits) implements RewardGateway {
    @Override public void send(RentalReturned event) { credits.post(event); }
}
