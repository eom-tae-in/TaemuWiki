package ch21;

import lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 손가락이 미끄러져 같은 요청이 20번 함께 왔어요. Redis의 표시가 있을 때와 없을 때를 견줘요. */
public class SameTime {
    static Map<String, Integer> count(List<String> all) {
        var m = new TreeMap<String, Integer>(); all.forEach(s -> m.merge(s, 1, Integer::sum)); return m;
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd21s", 20).run(Approvals.TABLES)) {
            var reached = new AtomicInteger();
            var approvals = new Approvals(db) {
                @Override public Answer approve(String t, String r, String k, String b) throws java.sql.SQLException { reached.incrementAndGet(); return super.approve(t, r, k, b); }
            };
            say("원본만:         %s", count(together(20, () -> approvals.approve("A", "U1", "k1", "B17"))));
            say("                원본까지 간 요청 %d번, 승인 %d건", reached.getAndSet(0), approvals.count());

            var gate = new Gate(lab.cmd(), approvals);
            gate.afterMark = () -> pause(50);                                   // 겹치게 하려고 조금 붙잡아요
            say("표시를 앞에 두면: %s", count(together(20, () -> gate.approve("A", "U1", "k2", "B18"))));
            say("                원본까지 간 요청 %d번, 승인 %d건", reached.getAndSet(0), approvals.count());
            say("잠시 뒤 다시:     %s", count(together(20, () -> gate.approve("A", "U1", "k2", "B18"))));
            say("                원본까지 간 요청 %d번", reached.getAndSet(0));
            lab.cmd().del("lab05:{A:U1}:idem:k2");
            say("표시가 사라져도:   %s, 원본까지 간 요청 %d번, 승인 %d건", gate.approve("A", "U1", "k2", "B18"), reached.get(), approvals.count());
            say("같은 키로 다른 자전거: %s", gate.approve("A", "U1", "k2", "B17"));
        }
    }
}
