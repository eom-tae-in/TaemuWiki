package ch22;

import lab.*;

import static lab.Lab.*;

/** 임대를 받은 직후 프라이머리가 죽어요. 복제본은 그 임대를 몰라요. */
public class LostInFailover {
    static final String KEY = "lab05:{A:B17}:lease";

    public static void main(String[] args) throws Exception {
        try (var two = new Pair()) {
            var a = new Lease(two.primary, KEY);
            check(a.take("owner-0", 60_000), "평소에는");
            say("평소: 임대를 받은 뒤 복제본이 확인한 수 %d", two.primary.waitForReplication(1, 500));
            a.free("owner-0"); two.primary.waitForReplication(1, 500);

            two.cutReplication();                                       // 복제가 밀리기 시작해요
            say("A가 프라이머리에서 잡기: %s", a.take("owner-A", 60_000));
            say("복제본이 확인한 수(0.2초 기다림): %d", two.primary.waitForReplication(1, 200));
            var b = new Lease(two.failover(), KEY);                      // 프라이머리가 죽고 복제본이 이어받아요
            say("새 프라이머리의 주인: %s, B가 잡기: %s", two.replica.get(KEY), b.take("owner-B", 60_000));
            say("A는 아직 자기 차례인 줄 알아요. 둘 다 잡았어요");
        }
    }
}
