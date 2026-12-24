package ch23;

import lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 100명이 같은 자전거를 눌러요. 락이 꼭 필요했나요? */
public class NeedLock {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd23c", 20)) {
            var bikes = new Bikes(db); var toDb = new AtomicInteger();
            var plain = together(100, () -> { toDb.incrementAndGet(); return bikes.approve("A", "B17", 7); });
            say("원본의 조건만:  승인 %d건, 원본까지 간 요청 %d번", Collections.frequency(plain, "1"), toDb.getAndSet(0));

            var lease = new Lease(lab.cmd(), "lab05:{A:B18}:lease");
            var locked = together(100, () -> {
                String me = UUID.randomUUID().toString();
                if (!lease.take(me, 3000)) return "다른 사람이 처리 중";
                try { toDb.incrementAndGet(); int n = bikes.approve("A", "B18", 7); pause(30); return n; } finally { lease.free(me); }
            });
            say("락을 앞에 두면:  승인 %d건, 원본까지 간 요청 %d번, 돌려보낸 요청 %d번", Collections.frequency(locked, "1"), toDb.getAndSet(0), Collections.frequency(locked, "다른 사람이 처리 중"));

            var broken = together(100, () -> { toDb.incrementAndGet(); return bikes.approve("B", "B17", 7); });
            say("락이 모두 사라져도 조건이 있으면:  승인 %d건", Collections.frequency(broken, "1"));
            db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7");
            // #region nocondition
            var naive = together(20, () -> {
                String s = db.one("SELECT bike_state FROM bike WHERE tenant_id='A' AND bike_id='B17'");
                if (!s.equals("AVAILABLE")) return "없음";
                db.update("UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'");
                return "승인";
            });
            // #endregion
            say("락도 조건도 없으면 20명 가운데:  승인 %d건", Collections.frequency(naive, "승인"));
        }
    }
}
