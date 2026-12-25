package ch23.mediator.receipt;

import ch23.mediator.rental.CloseRental;
import ch23.mediator.rewards.Points;
import java.time.Instant;

//#region mediator
/** 둘을 모두 아는 곳은 여기 하나. 대여와 보상은 서로 몰라요. */
public record ReturnScreen(CloseRental rentals, Points points) {
    public String close(String id, Instant at) {
        var closed = rentals.close(id, at);
        try {
            return points.pay(id, closed) + "점";
        } catch (RuntimeException e) {
            return "잠시 뒤 표시";              // 반납은 이미 끝났어요
        }
    }
}
//#endregion
