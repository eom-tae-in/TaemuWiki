package ch46;

import static kit.Kit.*;

import ch46.central.Flow;
import ch46.react.Bikes;
import ch46.react.Locks;
import ch46.react.Notices;
import ch46.react.Rentals;
import ch46.react.Watch;

/** 같은 대여를 중앙 조정과 사건 반응으로. 1분 뒤에 어떻게 되어 있는지 봐요. */
public class TwoWays {
    public static void main(String[] args) {
        int[] w = {18, 21, 21}; row(w, "자물쇠가", "중앙 조정", "사건 반응", "사건 반응 + 지켜보기");
        var bus = new Bus();
        for (String id : new String[]{"R1 열림", "R2 거절", "R3 조용"}) {
            var a = new Parts(); var flow = new Flow(a); flow.start(id); flow.tick();
            var b = new Parts(); bus = new Bus(); var plain = new Rentals(bus); new Bikes(bus, b); new Locks(bus, b); new Notices(bus, b); plain.start(id);
            var c = new Parts(); var bus2 = new Bus(); var watched = new Rentals(bus2); new Bikes(bus2, c); new Locks(bus2, c); new Notices(bus2, c); var watch = new Watch(bus2, c); watched.start(id); watch.tick();
            row(w, id.substring(3).replace("열림", "열고 답함").replace("거절", "거절함").replace("조용", "열고 답이 사라짐"), show(flow.at.get(id), a, id), show(plain.at.get(id), b, id), show(watched.at.get(id), c, id));
        }
        say("\n칸마다 (대여의 상태), (이용자가 받은 알림)이에요. 1분 뒤의 모습이에요.");
        say("\n[R3는 어디까지 왔나요?]");
        var p = new Parts(); var flow = new Flow(p); flow.start("R3 조용"); say("중앙 조정: 대여의 상태 = %s", flow.at.get("R3 조용"));
        say("사건 반응: 지나간 이벤트 = %s", String.join(", ", bus.log.get("R3 조용")));
    }
    static String show(String state, Parts p, String id) { return state + ", " + p.told.getOrDefault(id, "알림 없음"); }
}
