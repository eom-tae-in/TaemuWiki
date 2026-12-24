package moduta;

import static moduta.Db.*;
import static moduta.FeeTable.at;

import java.util.concurrent.*;

/** 부과가 옛 사실을 읽고 멈춘 사이에 반납이 처리되면? 대여 행을 잠글 때와 잠그지 않을 때를 견줘요. */
class LateCharge {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (String lock : new String[]{"", " FOR UPDATE"}) {
                db.run("fee.sql");
                var read = new CountDownLatch(1); var go = new CountDownLatch(1);
                var slow = new Charger(db); slow.lock = lock;
                slow.afterRead = () -> { read.countDown(); try { go.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); } };
                var notice = new Charger(db);
                try (var pool = Executors.newFixedThreadPool(2)) {
                    var charge = pool.submit(() -> slow.charge("R1", at("10:31:00"))); read.await();          // 반납을 모르는 채로 읽음
                    var returned = pool.submit(() -> notice.returned("R1", at("10:15:37")));
                    boolean waited; try { returned.get(700, TimeUnit.MILLISECONDS); waited = false; } catch (TimeoutException e) { waited = true; }
                    go.countDown(); charge.get(); returned.get();
                    say("%s: 반납 처리는 %s, %s", lock.isEmpty() ? "잠그지 않으면" : "대여 행을 잠그면", waited ? "기다림" : "먼저 끝남", notice.books("R1"));
                    must(notice.net("R1") == (lock.isEmpty() ? 800 : 400), "예상과 달라요");
                }
            }
        });
    }
}
