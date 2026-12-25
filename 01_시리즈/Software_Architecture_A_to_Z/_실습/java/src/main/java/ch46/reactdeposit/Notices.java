package ch46.reactdeposit;

import ch46.Bus;
import ch46.Parts;

/** 알림. 결과를 듣고 이용자에게 알려요. */
public class Notices {
    public Notices(Bus bus, Parts parts) {
        bus.on("자물쇠가 열림", id -> parts.tell(id, "출발하세요"));
        bus.on("자물쇠가 거절함", id -> parts.tell(id, "못 열었어요"));
        bus.on("보증금이 없음", id -> parts.tell(id, "보증금이 없어요"));
    }
}
