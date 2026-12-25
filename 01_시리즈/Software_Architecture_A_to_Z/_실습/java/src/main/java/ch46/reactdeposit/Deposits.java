package ch46.reactdeposit;

import ch46.Bus;
import ch46.Parts;

/** 보증금. 확보되면 받고, 자물쇠가 거절하면 돌려줘요. */
public class Deposits {
    public Deposits(Bus bus, Parts parts) {
        bus.on("자전거를 확보함", id -> bus.say(parts.takeDeposit(id) ? "보증금을 받음" : "보증금이 없음", id));
        bus.on("자물쇠가 거절함", parts::refund);
    }
}
