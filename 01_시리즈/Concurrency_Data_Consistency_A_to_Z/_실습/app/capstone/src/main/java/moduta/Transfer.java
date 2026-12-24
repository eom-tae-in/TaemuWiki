package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Stream;
import org.springframework.dao.*;

/** 포인트 송금: 네 사람이 서로 400번 보내고, 모든 요청이 두 번씩 와요. */
class Transfer {
    enum Said { SENT, REPLAY, NOT_ENOUGH, KEY_REUSED }
    final Db db; Transfer(Db db) { this.db = db; }

    // #region send
    Said send(String id, String from, String to, int points) {
        try {
            return db.tx.execute(s -> {
                Stream.of(from, to).sorted().forEach(this::lock);   // 늘 이름 순
                if (entry(id, from) != null)                        // 이미 했나요?
                    return entry(id, from) == -points
                            && Integer.valueOf(points).equals(entry(id, to))
                            ? Said.REPLAY : Said.KEY_REUSED;
                if (balance(from) < points) return Said.NOT_ENOUGH;
                move(id, from, -points);
                move(id, to, points);                               // 합은 늘 0
                return Said.SENT;
            });
        } catch (DuplicateKeyException e) { return Said.KEY_REUSED; }
    }
    // #endregion
    // #region move
    void move(String id, String who, int amount) {
        db.jdbc.sql("INSERT INTO point_entry VALUES (?, ?, ?)")
                .params(id, who, amount).update();
        db.jdbc.sql("UPDATE point_account SET balance = balance + ? "
                + "WHERE member_id = ?").params(amount, who).update();
    }
    // #endregion
    void lock(String who) { db.jdbc.sql("SELECT balance FROM point_account WHERE member_id = ? FOR UPDATE").param(who).query(Integer.class).single(); }
    Integer entry(String id, String who) { return db.jdbc.sql("SELECT amount FROM point_entry WHERE transfer_id = ? AND member_id = ?").params(id, who).query(Integer.class).optional().orElse(null); }
    int balance(String who) { return db.jdbc.sql("SELECT balance FROM point_account WHERE member_id = ?").param(who).query(Integer.class).single(); }

    /** 순서만 다른 예: 보내는 사람부터 잠가요. */
    Said fromFirst(String id, String from, String to, int points) {
        return db.tx.execute(s -> { lock(from); pause(); lock(to); if (entry(id, from) != null) return Said.REPLAY; if (balance(from) < points) return Said.NOT_ENOUGH; move(id, from, -points); move(id, to, points); return Said.SENT; });
    }
    /** 틀린 예: 잔액을 읽어 앱에서 계산하고 다시 써요. */
    Said readThenWrite(String id, String from, String to, int points) {
        int a = balance(from), b = balance(to); if (a < points) return Said.NOT_ENOUGH;
        db.jdbc.sql("UPDATE point_account SET balance = ? WHERE member_id = ?").params(a - points, from).update(); db.jdbc.sql("UPDATE point_account SET balance = ? WHERE member_id = ?").params(b + points, to).update(); return Said.SENT;
    }
    static void pause() { try { Thread.sleep(2); } catch (InterruptedException e) { throw new IllegalStateException(e); } }

    interface Way { Said send(String id, String from, String to, int points); }
    String rush(Way way, int times) throws Exception {
        db.run("transfer.sql"); var said = new ConcurrentHashMap<Said, AtomicInteger>(); var deadlocks = new AtomicInteger(); var random = new Random(3); var all = new ArrayList<Callable<Void>>();
        for (int i = 1; i <= 400; i++) {
            int a = 1 + random.nextInt(4), b = 1 + (a + random.nextInt(3)) % 4, points = 50 * (1 + random.nextInt(8)); String id = "T" + i;
            for (int t = 0; t < times; t++) all.add(() -> { while (true) try { said.computeIfAbsent(way.send(id, "M" + a, "M" + b, points), k -> new AtomicInteger()).incrementAndGet(); return null; } catch (PessimisticLockingFailureException e) { deadlocks.incrementAndGet(); Thread.sleep(ThreadLocalRandom.current().nextInt(20)); } });
        }
        try (var people = Executors.newFixedThreadPool(12)) { for (var f : people.invokeAll(all)) f.get(); }
        return new TreeMap<>(said) + ", 교착 " + deadlocks.get() + "번, 네 사람의 합 " + String.format("%,d", total()) + "점, 원장과 다른 잔액 " + off() + "명";
    }
    int total() { return db.jdbc.sql("SELECT SUM(balance) FROM point_account").query(Integer.class).single(); }
    int off() { return db.jdbc.sql("SELECT COUNT(*) FROM point_account a WHERE a.balance <> 1000 + COALESCE((SELECT SUM(amount) FROM point_entry e WHERE e.member_id = a.member_id), 0)").query(Integer.class).single(); }
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            var t = new Transfer(db); say("읽고 계산해서 쓰기, 400번: %s", t.rush(t::readThenWrite, 1)); must(t.total() != 4000, "합이 달라져야 해요");
            say("보내는 사람부터 잠그기, 400번: %s", t.rush(t::fromFirst, 1)); must(t.total() == 4000, "합");
            String right = t.rush(t::send, 2); say("이름 순으로 잠그기, 같은 요청이 두 번씩 400번: %s", right); must(t.total() == 4000 && t.off() == 0 && right.contains("교착 0번"), right);
            say("같은 번호로 다른 금액: %s", retold(t)); must(db.jdbc.sql("SELECT COUNT(*) FROM (SELECT transfer_id FROM point_entry GROUP BY transfer_id HAVING SUM(amount) <> 0 OR COUNT(*) <> 2) x").query(Integer.class).single() == 0, "두 줄, 합 0");
        });
    }
    static Said retold(Transfer t) throws Exception { t.db.run("transfer.sql"); t.send("K1", "M1", "M2", 100); return t.send("K1", "M1", "M2", 900); }
}
