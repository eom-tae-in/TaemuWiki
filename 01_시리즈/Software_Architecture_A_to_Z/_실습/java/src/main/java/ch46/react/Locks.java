package ch46.react;

import ch46.Bus;
import ch46.Parts;

/** 자물쇠. 확보되면 열어요. */
public class Locks {
    //#region locks
    public Locks(Bus bus, Parts parts) {
        bus.on("자전거를 확보함", id -> {
            switch (parts.open(id)) {
                case "열림" -> bus.say("자물쇠가 열림", id);
                case "거절" -> bus.say("자물쇠가 거절함", id);
                default -> { }                  // 답이 없으면 할 말이 없어요
            }
        });
    }
    //#endregion
}
