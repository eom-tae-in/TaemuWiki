package ch46.centraldeposit;

import ch46.Parts;
import java.util.TreeMap;

/** 차례를 아는 한 곳. */
public class Flow {
    public final TreeMap<String, String> at = new TreeMap<>(); final Parts parts;
    public Flow(Parts parts) { this.parts = parts; }

    public void start(String id) {
        at.put(id, "확보하는 중");
        if (!parts.hold(id)) { at.put(id, "거절됨"); return; }
        if (!parts.takeDeposit(id)) {
            parts.release(id); at.put(id, "취소됨");
            parts.tell(id, "보증금이 없어요"); return;
        }
        at.put(id, "여는 중");
        next(id, parts.open(id));
    }
    void next(String id, String answer) {
        switch (answer) {
            case "열림" -> { at.put(id, "타는 중"); parts.tell(id, "출발하세요"); }
            case "거절" -> {
                parts.refund(id); parts.release(id); at.put(id, "취소됨");
                parts.tell(id, "못 열었어요"); }
            default -> at.put(id, "확인 중");
        }
    }
    /** 가끔 돌면서 확인 중인 것을 다시 물어요. */
    public void tick() {
        for (String id : at.keySet())
            if (at.get(id).equals("확인 중")) next(id, parts.ask(id));
    }
}
