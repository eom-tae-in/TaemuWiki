package ch23;

import io.lettuce.core.ScriptOutputType;
import lab.*;

import static lab.Lab.*;

/** 번호표를 Redis가 나눠 줘요. 장애 전환 뒤에도 번호가 커지기만 할까요? 순서는 늘 맞을까요? */
public class NumberGoesBack {
    static final String LEASE = "lab05:{A:J1}:lease", FENCE = "lab05:{A:J1}:fence";

    public static void main(String[] args) throws Exception {
        try (var two = new Pair(); var db = Db.mysql("rd23b", 4).run(Fence.TABLE)) {
            two.primary.set(FENCE, "41"); two.primary.waitForReplication(1, 1000);
            two.cutReplication();
            long a = two.primary.incr(FENCE);
            say("A가 받은 번호: %d. 복제되기 전에 프라이머리가 죽어요", a);
            long b = two.failover().incr(FENCE);
            say("새 프라이머리에서 B가 받은 번호: %d", b);
            check(a, b, "같은 번호가 두 번 나와요");
            say("A 저장 %d행, B 저장 %d행 → %s", Fence.save(db, "A의 결과", a), Fence.save(db, "B의 결과", b), Fence.now(db));

            say("번호와 임대를 따로 받으면");
            var redis = two.replica; redis.del(LEASE); redis.set(FENCE, "50");
            long slow = redis.incr(FENCE), fast = redis.incr(FENCE);          // C가 51, D가 52를 받고
            var lease = new Lease(redis, LEASE);
            boolean d = lease.take("D", 60_000);                              // D가 먼저 임대를 잡아 일을 끝내요
            db.update("UPDATE job_result SET last_fence = 40"); Fence.save(db, "D의 결과", fast); lease.free("D");
            boolean c = lease.take("C", 60_000);
            say("   D 임대 %s, 번호 %d로 저장. 그다음 C 임대 %s, 번호 %d로 저장 %d행", d, fast, c, slow, Fence.save(db, "C의 결과", slow));

            // #region together
            String[] keys = {LEASE, FENCE};                                   // 같은 해시태그라 한 서버에 있어요
            Long n = redis.eval(Guard.script("lease.lua"), ScriptOutputType.INTEGER, keys, "E", "60000");
            // #endregion
            lease.free("C");
            Long m = redis.eval(Guard.script("lease.lua"), ScriptOutputType.INTEGER, keys, "E", "60000");
            say("한 번에 받으면: C가 쥐고 있을 때 %d, 놓은 뒤 %d로 저장 %d행", n, m, Fence.save(db, "E의 결과", m));
        }
    }
}
