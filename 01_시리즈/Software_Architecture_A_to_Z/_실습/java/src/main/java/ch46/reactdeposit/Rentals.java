package ch46.reactdeposit;

import ch46.Bus;
import java.util.TreeMap;

/** 대여. 부탁을 내보내고 결과를 들어요. */
public class Rentals {
    public final TreeMap<String, String> at = new TreeMap<>(); final Bus bus;
    public Rentals(Bus bus) {
        this.bus = bus;
        bus.on("자물쇠가 열림", id -> at.put(id, "타는 중"));
        bus.on("자물쇠가 거절함", id -> at.put(id, "취소됨"));
        bus.on("보증금이 없음", id -> at.put(id, "취소됨"));
    }
    public void start(String id) {
        at.put(id, "부탁함"); bus.say("대여를 부탁함", id);
    }
}
