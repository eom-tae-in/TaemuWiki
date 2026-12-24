package moduta;

import static moduta.Db.*;

import io.lettuce.core.RedisClient;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.dao.*;

/** 연습문제 36~42의 답을 실제로 확인해요. */
class Answers10 {
    public static void main(String[] args) throws Exception {
        Db.each(db -> { repair(db); morning(db); clinic(db); seats(db); coupons(db); split(db); });
        // 38. 연결 10개를 나누기
        int busy = (int) (80 * 3 * 0.025), left = 10 - busy, map = left * 1000 / 20;
        System.out.printf("38. 승인과 반납이 세 배로 몰리면 연결 %d개, 지도에 줄 자리 %d개, 지도는 1초에 %d건(700건의 %.0f%%)%n", busy, left, map, map * 100.0 / 700);
        System.exit(0);
    }

    /** 36. 상태 하나가 늘었을 때, 허락하는 것을 적은 조건과 막는 것을 적은 조건 */
    static void repair(Db db) {
        db.jdbc.sql("DROP TABLE IF EXISTS answer_bike").update(); db.jdbc.sql("CREATE TABLE answer_bike (bike_id VARCHAR(8) PRIMARY KEY, bike_state VARCHAR(12) NOT NULL, version_no INTEGER NOT NULL)").update();
        db.jdbc.sql("INSERT INTO answer_bike VALUES ('B17', 'REPAIR', 7)").update();
        String sql = "UPDATE answer_bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE bike_id = 'B17' AND version_no = 7 AND ";
        int allow = db.jdbc.sql(sql + "bike_state = 'AVAILABLE'").update(), deny = db.jdbc.sql(sql + "bike_state <> 'HELD'").update();
        say("36. 점검 중인 B17에 승인 UPDATE: bike_state = 'AVAILABLE'이면 %d행, bike_state <> 'HELD'이면 %d행", allow, deny); must(allow == 0 && deny == 1, "36");
        db.jdbc.sql("DROP TABLE answer_bike").update();
    }

    /** 37. 아침 대사에서 나온 대여 셋을 같은 반납을 다시 불러 고쳐요 */
    static void morning(Db db) throws Exception {
        db.run("fee.sql"); db.run("event.sql"); db.jdbc.sql("DELETE FROM rental").update(); var c = new Charger(db); var rewards = new Rewards(db); var topic = Topic.fresh("answer", 1);
        for (String id : List.of("A", "B", "C")) db.jdbc.sql("INSERT INTO rental VALUES ('A', ?, 1, '2026-05-18 00:00:37', ?)").params(id, Charger.utc(Station.BACK)).update();
        Map.of("A", 1, "B", 3, "C", 2).forEach((id, blocks) -> { for (int b = 1; b <= blocks; b++) c.insert(id, 1, b); });
        for (String id : List.of("A", "B")) { rewards.accept(Returning.news(id)); db.jdbc.sql("INSERT INTO outbox (event_id, tenant_id, ride_id, version_no, body) VALUES (?, 'A', ?, 1, ?)").params("RETURN-" + id, id, Returning.news(id).body()).update(); }
        db.jdbc.sql("UPDATE outbox SET sent_at = CURRENT_TIMESTAMP(6) WHERE ride_id = 'B'").update();
        say("37. 요금 합 %,d원, 규칙대로면 %,d원. 대사: %s", c.net("A") + c.net("B") + c.net("C"), 3 * Audit.shouldPay(db, "A"), Audit.problems(db));
        for (String id : List.of("A", "B", "C")) new Returning(db).returned(id, Station.BACK);
        say("37. 같은 반납을 다시 부른 뒤: A %s / B %s / C %s", c.books("A"), c.books("B"), c.books("C"));
        int sent = new Relay(db, topic).once(); var a = rewards.accept(Returning.news("A")); var third = rewards.accept(Returning.news("C"));
        say("37. 릴레이가 보낸 소식 %d건, 보상 소비자의 답 A %s, C %s. 대사 문제 %d건", sent, a, third, Audit.problems(db).size());
        must(sent == 2 && a == Rewards.Result.REPLAY && third == Rewards.Result.APPLIED && Audit.problems(db).isEmpty(), "37");
    }

    /** 39. 병원 예약: 시간마다 한 줄. 예약과 문자가 함께 남아요 */
    static void clinic(Db db) throws Exception {
        for (String t : List.of("clinic_slot", "clinic_message", "clinic_booking")) db.jdbc.sql("DROP TABLE IF EXISTS " + t).update();
        db.jdbc.sql("CREATE TABLE clinic_slot (slot_at VARCHAR(5) PRIMARY KEY, patient_id VARCHAR(8) NULL)").update(); db.jdbc.sql("CREATE TABLE clinic_message (message_id VARCHAR(40) PRIMARY KEY)").update();
        db.jdbc.sql("CREATE TABLE clinic_booking (booking_id VARCHAR(8) PRIMARY KEY, slot_at VARCHAR(5) NOT NULL UNIQUE, booking_state VARCHAR(8) NOT NULL)").update();
        for (String t : List.of("10:00", "10:10", "10:20")) db.jdbc.sql("INSERT INTO clinic_slot VALUES (?, NULL)").param(t).update();
        var ok = new AtomicInteger(); var go = new CountDownLatch(1);
        try (var people = Executors.newFixedThreadPool(20)) { for (int i = 1; i <= 50; i++) { String me = "P" + i; people.submit(() -> { go.await(); if (book(db, me, "10:00")) ok.incrementAndGet(); return null; }); } go.countDown(); }
        String who = at(db, "10:00"); book(db, "P90", "10:10");
        boolean full = move(db, who, "10:00", "10:10"); String stays = at(db, "10:00"); boolean free = move(db, who, "10:00", "10:20");
        say("39. 10:00에 50명: 예약 %d건, 문자 %d건. 찬 시간으로 옮기기 %s(10:00은 %s), 빈 시간으로 옮기기 %s(10:00은 %s)", ok.get(), db.count("clinic_message") - 2, yes(full), stays.equals(who) ? "그대로" : "잃음", yes(free), at(db, "10:00") == null ? "비었음" : "남음");
        must(ok.get() == 1 && !full && stays.equals(who) && free && at(db, "10:00") == null, "39");
        db.jdbc.sql("INSERT INTO clinic_booking VALUES ('K1', '10:00', 'CANCELED')").update(); String again;
        try { db.jdbc.sql("INSERT INTO clinic_booking VALUES ('K2', '10:00', 'BOOKED')").update(); again = "됨"; } catch (DuplicateKeyException e) { again = "유일 제약에 걸림"; }
        say("39. 취소한 줄을 남겨 둔 표에서 같은 시간 다시 예약: %s", again); must(!again.equals("됨"), "39 취소");
        for (String t : List.of("clinic_slot", "clinic_message", "clinic_booking")) db.jdbc.sql("DROP TABLE " + t).update();
    }
    static boolean book(Db db, String who, String at) { return db.tx.execute(s -> { if (take(db, who, at) != 1) return false; message(db, "BOOK-" + who + "-" + at); return true; }); }
    static boolean move(Db db, String who, String from, String to) {
        return db.tx.execute(s -> { if (take(db, who, to) != 1) return false; db.jdbc.sql("UPDATE clinic_slot SET patient_id = NULL WHERE slot_at = ? AND patient_id = ?").params(from, who).update(); message(db, "MOVE-" + who + "-" + to); return true; });
    }
    static int take(Db db, String who, String at) { return db.jdbc.sql("UPDATE clinic_slot SET patient_id = ? WHERE slot_at = ? AND patient_id IS NULL").params(who, at).update(); }
    static void message(Db db, String id) { db.jdbc.sql("INSERT INTO clinic_message VALUES (?)").param(id).update(); }
    static String at(Db db, String at) { return db.jdbc.sql("SELECT patient_id FROM clinic_slot WHERE slot_at = ?").param(at).query((r, i) -> Optional.ofNullable(r.getString(1))).single().orElse(null); }

    /** 40. 좌석: 늦은 결제와, 기한이 지난 자리를 푸는 작업 */
    static void seats(Db db) throws Exception {
        var s = new Seats(db); var three = List.of("A01", "A02", "A03");
        s.fresh(); s.hold("B-1", "M1", three); expire(db); s.hold("B-2", "M2", List.of("A02"));
        int rows = db.jdbc.sql("UPDATE seat SET paid = 1 WHERE booking_id = 'B-1'").update();
        s.fresh(); s.hold("B-1", "M1", three); expire(db); s.hold("B-2", "M2", List.of("A02")); boolean late = s.pay("B-1", 3); int left = db.jdbc.sql("SELECT COUNT(*) FROM seat WHERE paid = 1").query(Integer.class).single();
        s.fresh(); s.hold("B-1", "M1", three); expire(db); boolean nobody = s.pay("B-1", 3);
        say("40. 행 수를 안 보면 결제된 자리 %d개. 행 수를 보면 결제 %s, 결제된 자리 %d개. 기한은 지났지만 아무도 안 잡았으면 결제 %s", rows, yes(late), left, yes(nobody)); must(rows == 2 && !late && left == 0 && nobody, "40");
        int paid = 0, freed = 0, broken = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 40; i++) {
                s.fresh(); s.hold("B-1", "M1", three); expire(db); var gate = new CyclicBarrier(2);
                var pay = pool.submit(() -> { gate.await(); return s.pay("B-1", 3); });
                var free = pool.submit(() -> { gate.await(); return db.jdbc.sql("UPDATE seat SET booking_id = NULL, hold_until = NULL WHERE paid = 0 AND hold_until < CURRENT_TIMESTAMP(6)").update(); });
                boolean p = pay.get(); int f = free.get(); if (p && f == 0) paid++; else if (!p && f == 3) freed++; else broken++;
            }
        }
        say("40. 결제와 푸는 작업을 40번 겹침: 결제가 이김 %d번, 푸는 작업이 이김 %d번, 반씩 섞임 %d번", paid, freed, broken); must(broken == 0, "40 겹침");
    }
    static void expire(Db db) { db.jdbc.sql("UPDATE seat SET hold_until = CURRENT_TIMESTAMP(6) - INTERVAL '1' MINUTE WHERE booking_id IS NOT NULL").update(); }

    /** 41. 쿠폰: Redis는 문지기, DB가 100장을 지켜요 */
    static void coupons(Db db) throws Exception {
        var c = new Coupons(db); String gate = "answer:gate", seen = "answer:seen"; var client = RedisClient.create("redis://" + System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost") + ":36379");
        try (var link = client.connect()) {
            var redis = link.sync(); db.run("transfer.sql"); redis.set(gate, "100"); int pass = 0;
            for (int i = 1; i <= 300; i++) if (redis.decr(gate) >= 0 && ++pass > 3) c.issue("M" + i);                     // 통과한 처음 셋은 DB에 적기 전에 꺼졌어요
            int first = c.issued(); redis.set(gate, "" + c.left()); for (int i = 301; i <= 400; i++) if (redis.decr(gate) >= 0) c.issue("M" + i);
            say("41. Redis를 100명이 통과했는데 나간 쿠폰 %d장. DB의 남은 수로 다시 맞춘 뒤 %d장", first, c.issued()); must(first == 97 && c.issued() == 100, "41");
            redis.set(gate, "30"); int sold = 0; for (int i = 401; i <= 500; i++) if (redis.decr(gate) >= 0 && c.issue("M" + i) == Coupons.Said.SOLD_OUT) sold++;
            say("41. Redis가 옛 값 30으로 돌아감: 통과했지만 DB에서 \"다 나갔어요\" %d명, 나간 쿠폰 %d장", sold, c.issued()); must(sold == 30 && c.issued() == 100, "41 옛 값");
            db.run("transfer.sql"); redis.set(gate, "100"); for (int i = 1; i <= 300; i++) for (int t = 0; t < 2; t++) if (redis.decr(gate) >= 0) c.issue("M" + i); int twice = c.issued();
            db.run("transfer.sql"); redis.set(gate, "100"); redis.del(seen); for (int i = 1; i <= 300; i++) for (int t = 0; t < 2; t++) if (redis.sadd(seen, "M" + i) == 1 && redis.decr(gate) >= 0) c.issue("M" + i);
            say("41. 저마다 이어서 두 번 누름: 수만 세면 %d장, 처음 온 사람인지 먼저 보면 %d장", twice, c.issued()); must(twice == 50 && c.issued() == 100, "41 두 번"); redis.del(gate, seen);
        } finally { client.shutdown(); }
    }

    /** 42. 한 사람이 셋에게 나눠 보내기 */
    static void split(Db db) throws Exception {
        var t = new Transfer(db); db.run("transfer.sql"); var said = new ConcurrentHashMap<Transfer.Said, Integer>(); var go = new CountDownLatch(1); var dead = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (int k = 0; k < 2; k++) for (int i = 1; i <= 20; i++) { String id = "D" + i, from = "M" + (1 + i % 4); pool.submit(() -> { go.await(); try { said.merge(share(db, t, id, from, 50), 1, Integer::sum); } catch (PessimisticLockingFailureException e) { dead.incrementAndGet(); } return null; }); }
            go.countDown();
        }
        int sum = db.jdbc.sql("SELECT SUM(balance) FROM point_account").query(Integer.class).single(), rows = db.count("point_entry"), odd = db.jdbc.sql("SELECT COUNT(*) FROM (SELECT transfer_id FROM point_entry GROUP BY transfer_id HAVING SUM(amount) <> 0 OR COUNT(*) <> 4) x").query(Integer.class).single();
        say("42. 셋에게 50점씩 20건을 두 번씩: %s, 교착 %d번, 네 사람의 합 %,d점, 원장 %d줄, 합이 0이 아니거나 네 줄이 아닌 송금 %d건", new TreeMap<>(said), dead.get(), sum, rows, odd); must(dead.get() == 0 && sum == 4000 && odd == 0 && rows == 80, "42");
        var poor = share(db, t, "D99", "M1", 400); say("42. 1,200점이 필요한데 모자람: %s, 원장 %d줄 그대로", poor, db.count("point_entry")); must(poor == Transfer.Said.NOT_ENOUGH && db.count("point_entry") == 80, "42 부족");
        db.jdbc.sql("UPDATE point_account SET balance = balance + 100 WHERE member_id = 'M2'").update();
        say("42. 원장 없이 M2의 잔액만 100점 올린 뒤 대사: %s", db.jdbc.sql("SELECT a.member_id, a.balance - 1000 - COALESCE((SELECT SUM(e.amount) FROM point_entry e WHERE e.member_id = a.member_id), 0) FROM point_account a ORDER BY 1").query((r, i) -> r.getString(1) + " " + r.getInt(2)).list());
    }
    // #region share
    /** 보내는 사람 한 줄, 받는 사람마다 한 줄. 모두 이름 순으로 잠가요. */
    static Transfer.Said share(Db db, Transfer t, String id, String from, int each) {
        var all = List.of("M1", "M2", "M3", "M4");
        return db.tx.execute(s -> {
            all.forEach(t::lock);                                // 늘 이름 순
            if (t.entry(id, from) != null) return Transfer.Said.REPLAY;
            int total = each * (all.size() - 1);
            if (t.balance(from) < total) return Transfer.Said.NOT_ENOUGH;
            for (String who : all)
                t.move(id, who, who.equals(from) ? -total : each);
            return Transfer.Said.SENT;
        });
    }
    // #endregion
    static String yes(boolean b) { return b ? "됨" : "안 됨"; }
}
