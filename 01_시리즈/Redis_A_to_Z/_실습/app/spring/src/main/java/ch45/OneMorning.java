package ch45;

import bike.outbox.OutboxRelay;
import bike.view.*;
import lab.*;

import java.util.concurrent.*;

import static ch45.Street.*;
import static lab.Lab.*;

/** 자전거 한 대의 아침. 늦은 조회, 두 사람의 경쟁, 잃어버린 답, 다시 보내기를 한 줄에 이어요. */
public class OneMorning {
    static Street street; static int s1, s2, n;
    static void row(String what, Object said) { say("%2d %s %s %s %s", ++n, pad(what, 31), pad("" + said, 20), pad(look(s2, "A", "B17"), 11), street.source("A", "B17")); }

    public static void main(String[] args) throws Exception {
        try (var st = new Street("rd45m")) {
            street = st; s1 = st.server(); s2 = st.server();
            var cache = st.app(0).getBean(SharedCache.class); var relay = st.app(0).getBean(OutboxRelay.class); var view = st.app(1).getBean(BikeView.class);
            say("%s %s %s %s", pad("   일", 34), pad("답", 20), pad("화면", 11), "원본");
            row("모두가 B17을 보고 있어요", "");
            var late = view.source("A", "B17");                               // 조회 X가 7을 읽고 멈췄어요
            row("조회 X가 원본에서 7을 읽고 멈춤", "");

            try (var road = new Relay(s1, 0); var both = Executors.newVirtualThreadPerTaskExecutor()) {
                var inside = new CountDownLatch(1);
                Names.ready = () -> { inside.countDown(); pause(300); };     // U1이 자전거를 쥔 채 0.3초
                road.swallowReplies(true);                                    // U1에게 가는 답은 사라져요
                var u1 = both.submit(() -> approve(road.port(), "A", "U1", "k1", "B17")); inside.await(); Names.ready = () -> { };
                var u2 = both.submit(() -> approve(s2, "A", "U2", "k2", "B17"));
                var a2 = u2.get(); var a1 = u1.get();
                row("U1이 승인, 답이 오다 사라짐", a1);
                row("U2도 같은 때 승인", a2);
            }
            relay.once();
            row("바뀐 소식이 Redis에 도착", "8을 알림");
            row("X가 이제야 7을 저장하려 함", cache.fill(late));
            var again = approve(s2, "A", "U1", "k1", "B17");
            row("U1이 k1로 다시 보냄", again);
            row("U1이 k1로 B18을 요청", approve(s2, "A", "U1", "k1", "B18"));
            row("U1이 B 지역의 B17을 요청", approve(s2, "B", "U1", "k1", "B17"));
            var back = giveBack(s1, "A", "B17", 8); relay.once();
            row("U1이 반납", "버전 " + back.body());
            var u2 = approve(s1, "A", "U2", "k3", "B17"); relay.once();
            row("U2가 새 번호 k3로 승인", u2);
            row("U1이 옛 k1을 또 보냄", approve(s1, "A", "U1", "k1", "B17"));

            say("앱을 거치지 않은 검사"); st.audit().forEach(l -> say("   %s", l));
            say("   승인 기록: %s", st.db.rows("SELECT approval_id, rider_id, idem_key, held_version FROM approval ORDER BY held_version"));
            say("   A/B18 %s, B/B17 %s", st.source("A", "B18"), st.source("B", "B17"));
            check(st.audit().stream().allMatch(l -> l.endsWith(": 0")), "여섯 검사가 모두 0"); check(8, Integer.parseInt(again.toString().replaceAll(".*버전 ", "")), "처음 답 그대로");
        }
    }
}
