package ch46.reactdeposit;

import ch46.Bus;
import ch46.Parts;

/** 자전거. 확보하고 놓아줘요. */
public class Bikes {
    public Bikes(Bus bus, Parts parts) {
        bus.on("대여를 부탁함", id -> {
            if (parts.hold(id)) bus.say("자전거를 확보함", id);
        });
        bus.on("자물쇠가 거절함", parts::release);
        bus.on("보증금이 없음", parts::release);
    }
}
