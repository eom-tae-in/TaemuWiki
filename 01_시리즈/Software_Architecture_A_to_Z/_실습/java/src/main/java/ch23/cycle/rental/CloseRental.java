package ch23.cycle.rental;

import ch23.cycle.rewards.Points;
import java.time.Instant;
import java.util.*;

//#region rental
/** 반납하고, 화면에 보여 줄 포인트까지 물어봐요. */
public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>();
    public Points points;                          // 대여가 보상을 알아요

    public String close(String id, Instant at) {
        closed.put(id, at);
        return points.pay(id) + "점";
    }
}
//#endregion
