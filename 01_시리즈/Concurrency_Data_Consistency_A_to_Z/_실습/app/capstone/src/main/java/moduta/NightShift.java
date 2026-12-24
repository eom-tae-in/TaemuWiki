package moduta;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.*;
import java.util.*;
import java.util.concurrent.Executors;
import org.apache.kafka.clients.producer.*;

/** 밤새 도는 프로세스 하나. 언제 죽을지 몰라요. args: DB, 토픽, 맡은 일, 시작한 때(ms), 포트나 이름 */
class NightShift {
    static final int SPEED = 300;                                                                     // 1초가 5분
    static void gap() { try { Thread.sleep(60); } catch (InterruptedException e) { throw new IllegalStateException(e); } }      // 두 일 사이의 틈을 넓혀요
    static Instant now(long startedAt) { return FeeTable.at("09:00:00").plusMillis((System.currentTimeMillis() - startedAt) * SPEED); }

    public static void main(String[] args) throws Exception {
        var db = new Db(args[0]); var topic = new Topic(args[1]); long t0 = Long.parseLong(args[3]);
        switch (args[2]) {
            case "요금" -> { var c = new Charger(db); ready(); while (true) { for (String id : rides(db)) { c.charge(id, now(t0)); gap(); } Thread.sleep(200); } }
            case "반납" -> { var r = new Returning(db); r.beforeCommit = NightShift::gap; serve(args[4], (id, at) -> r.returned(id, at)); }
            case "정산 없는 반납" -> { var r = new Returning(db); r.settle = false; r.beforeCommit = NightShift::gap; serve(args[4], (id, at) -> r.returned(id, at)); }
            case "릴레이" -> { var r = new Relay(db, topic); r.afterSend = NightShift::gap; ready(); while (true) if (r.once() == 0) Thread.sleep(100); }
            case "보상" -> { var w = new Rewards(db); consume(topic, args[4], body -> { if (w.accept(Reward.of(body)) != Rewards.Result.APPLIED) System.out.println("이미 받음"); }); }
            // 지킴이가 없는 판: 흔히 처음에 이렇게 써요
            case "그냥 요금" -> {
                ready(); Instant last = now(t0);
                while (true) {
                    Instant now = now(t0);
                    for (String id : rides(db)) {
                        // #region naive-fee
                        // 지난 실행 뒤로 새로 시작된 구간만큼 더해요. last는 메모리에 있어요
                        int more = blocks(db, id, now) - blocks(db, id, last);
                        for (int i = 0; i < more; i++)
                            db.jdbc.sql("INSERT INTO plain_fee VALUES (?, 200)")
                                    .param(id).update();
                        // #endregion
                        gap();
                    }
                    last = now; Thread.sleep(200);
                }
            }
            case "그냥 반납" -> { var p = Topic.producer(); serve(args[4], (id, at) -> {
                // #region naive-return
                int first = db.jdbc.sql("UPDATE rental SET returned_at = ? "
                        + "WHERE rental_id = ? AND returned_at IS NULL")
                        .params(Charger.utc(at), id).update();   // 커밋
                gap();                                                   // 기록
                if (first == 1) send(p, topic, id);              // 그다음에 발행
                // #endregion
            }); }
            case "그냥 보상" -> consume(topic, args[4], body -> {
                // #region naive-reward
                db.jdbc.sql("INSERT INTO plain_reward VALUES (?, 200)")
                        .param(Reward.of(body).rideId()).update();
                // #endregion
            });
            default -> throw new IllegalArgumentException(args[2]);
        }
    }
    static List<String> rides(Db db) { return db.jdbc.sql("SELECT rental_id FROM rental WHERE returned_at IS NULL ORDER BY rental_id").query(String.class).list(); }
    static int blocks(Db db, String id, Instant asOf) { var r = db.jdbc.sql("SELECT started_at FROM rental WHERE rental_id = ?").param(id).query((x, i) -> Charger.instant(x.getObject(1, LocalDateTime.class))).single(); return FeeKt.blocks(FeeKt.RULE_1, r, null, asOf); }
    static void send(Producer<String, String> p, Topic topic, String id) { try { p.send(new ProducerRecord<>(topic.name, id, Returning.news(id).body())).get(); } catch (Exception e) { throw new IllegalStateException(e); } }
    static void ready() { System.out.println("준비"); }

    interface Return { void take(String id, Instant at); }
    static void serve(String port, Return what) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(port)), 0); s.setExecutor(Executors.newFixedThreadPool(4));
        s.createContext("/", x -> { var q = x.getRequestURI().getPath().split("/"); int code = 200; try { what.take(q[1], Instant.parse(q[2])); } catch (RuntimeException e) { code = 503; } x.sendResponseHeaders(code, -1); x.close(); });
        s.start(); ready(); Thread.currentThread().join();
    }
    interface Take { void body(String body); }
    static void consume(Topic topic, String name, Take what) throws Exception {
        try (var c = Topic.consumer("rewards-" + topic.name, "group.instance.id", name, "session.timeout.ms", 10000)) {
            c.subscribe(List.of(topic.name)); ready();
            while (true) for (var r : c.poll(Duration.ofMillis(200))) { what.body(r.value()); gap(); c.commitSync(); }
        }
    }
}
