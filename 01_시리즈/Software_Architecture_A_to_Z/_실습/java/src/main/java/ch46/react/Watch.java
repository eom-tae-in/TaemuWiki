package ch46.react;

import ch46.Bus;
import ch46.Parts;
import java.util.TreeSet;

/** 끝나지 않은 대여를 지켜보는 곳. 차례는 몰라도 시작과 끝은 알아야 해요. */
public class Watch {
    final TreeSet<String> waiting = new TreeSet<>(); final Bus bus; final Parts parts;
    //#region watch
    public Watch(Bus bus, Parts parts) {
        this.bus = bus; this.parts = parts;
        bus.on("대여를 부탁함", waiting::add);
        bus.on("자물쇠가 열림", waiting::remove);
        bus.on("자물쇠가 거절함", waiting::remove);
    }
    public void tick() {
        for (String id : new TreeSet<>(waiting)) bus.say(
                parts.ask(id).equals("열림") ? "자물쇠가 열림" : "자물쇠가 거절함", id);
    }
    //#endregion
}
