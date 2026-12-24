package moduta;

import static moduta.Db.*;

import java.util.List;
import java.util.concurrent.*;

/** 릴레이가 둘이면 같은 대여의 이벤트가 앞질러 갈 수 있어요. 첫째가 느린 경우를 만들어요. */
class TwoRelays {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (boolean careful : new boolean[]{false, true}) {
                db.run("event.sql"); var topic = Topic.fresh("ordered", 1);
                for (int v = 8; v <= 10; v++) db.jdbc.sql("INSERT INTO outbox (event_id, tenant_id, ride_id, version_no, body) VALUES (?, 'A', 'R1', ?, ?)").params("E" + v, v, new Reward("A", "E" + v, "R1", "RETURN", 0, v).body()).update();
                var picked = new CountDownLatch(1); var go = new CountDownLatch(1);
                var slow = new Relay(db, topic) {
                    @Override List<Row> pick() { return careful ? super.pick() : careless(db); }
                    @Override void send(Row r) { picked.countDown(); try { go.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); } super.send(r); }
                };
                var fast = new Relay(db, topic) { @Override List<Row> pick() { return careful ? super.pick() : careless(db); } };
                try (var pool = Executors.newSingleThreadExecutor()) {
                    var first = pool.submit(slow::once); picked.await();
                    fast.once(); go.countDown(); first.get();
                    while (fast.once() > 0) { }                                       // 남은 것
                }
                var order = topic.all().stream().map(r -> Reward.of(r.value()).version()).toList();
                say("%s: 토픽에 쌓인 차례 %s", careful ? "앞 이벤트가 남았으면 건너뜀" : "안 잠긴 줄을 바로 가져감", order);
                must(order.equals(List.of(8, 9, 10)) == careful, "예상과 달라요");
            }
        });
    }
    // #region careless
    /** 잠긴 줄만 건너뛰어요. 앞줄이 아직 안 갔는지는 안 봐요. */
    static List<Relay.Row> careless(Db db) {
        return db.jdbc.sql("""
                SELECT event_id, ride_id, body FROM outbox
                WHERE sent_at IS NULL ORDER BY created_at LIMIT 1
                FOR UPDATE SKIP LOCKED
                """).query((r, i) -> new Relay.Row(r.getString(1),
                        r.getString(2), r.getString(3))).list();
    }
    // #endregion
}
