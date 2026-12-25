package ch23.cycle.rewards;

import ch23.cycle.rental.CloseRental;

//#region rewards
public class Points {
    public CloseRental rentals;                    // 보상도 대여를 알아요
    public Runnable outage = () -> { };

    public int pay(String id) {
        outage.run();
        return ch23.Policy.points(rentals.closed.get(id));
    }
}
//#endregion
