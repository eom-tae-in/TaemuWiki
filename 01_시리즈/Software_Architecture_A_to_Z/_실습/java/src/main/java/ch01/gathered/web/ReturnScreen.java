package ch01.gathered.web;

import ch01.gathered.reward.ReturnPoints;
import java.time.Instant;

public class ReturnScreen {
    private final ReturnPoints points = new ReturnPoints();

    public String message(String tenant, Instant at) {
        return points.of(tenant, at) + "점이 쌓여요";
    }
}
