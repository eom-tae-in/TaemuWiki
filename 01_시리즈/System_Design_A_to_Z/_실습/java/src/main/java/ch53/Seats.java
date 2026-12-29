package ch53;

import static lab.Lab.*;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 자리를 잡고, 결제하고, 답이 사라져요. 확보 시간이 지난 자리를 어떻게 풀지 세 가지로 바꿔 봐요.
 * 시간은 줄였어요(확보 5분 → 1초). 자리와 주문은 PostgreSQL에, 결제사는 이 파일 안의 대역이에요.
 */
public class Seats {
    static final int SEATS = 100, PEOPLE = 420; static final long HOLD = 1_000, VALID = 2_200;      // 밀리초
    enum Way {
        LOOSE("풀고, 승인이 오면 발권"), REFUND("풀고, 늦은 승인은 환불"), CHECK("요청했으면 확인할 때까지");
        final String title; Way(String t) { title = t; }
    }

    // ---- 결제사의 대역. 진짜 결제사와는 연결하지 않아요
    enum Pay { NONE, WAITING, DONE, FAILED, EXPIRED, CANCELED }
    static final class Payer {
        final Map<String, Pay> book = new ConcurrentHashMap<>(); final Map<String, Long> begun = new ConcurrentHashMap<>();
        final AtomicInteger canceled = new AtomicInteger(); final ScheduledExecutorService clock = Executors.newScheduledThreadPool(4);
        final java.util.function.Consumer<String> webhook; final Random luck = new Random(53);
        Payer(java.util.function.Consumer<String> webhook) { this.webhook = webhook; }

        /** 답이 오면 DONE이나 FAILED, 답이 사라지면 NONE. 답이 사라져도 결제는 됐을 수 있어요. */
        Pay approve(String key) throws InterruptedException {
            int kind; long hook; synchronized (luck) { kind = luck.nextInt(100); hook = 200 + luck.nextInt(1_800); }
            begun.put(key, System.currentTimeMillis()); Thread.sleep(50);
            if (kind < 70) { book.put(key, Pay.DONE); return Pay.DONE; }                              // 평소
            if (kind < 77) { book.put(key, Pay.FAILED); return Pay.FAILED; }                          // 한도 초과
            if (kind < 88) { book.put(key, Pay.DONE); clock.schedule(() -> webhook.accept(key), hook, TimeUnit.MILLISECONDS); }   // 됐는데 답이 사라짐
            else if (kind < 94) { book.put(key, Pay.WAITING);                                         // 카드사가 늦게 답함
                clock.schedule(() -> { book.put(key, Pay.DONE); webhook.accept(key); }, 1_500, TimeUnit.MILLISECONDS); }
            else if (kind < 97) book.put(key, Pay.DONE);                                              // 됐는데 답도 통지도 사라짐
            Thread.sleep(150); return Pay.NONE;                                                       // 97~99: 요청이 닿지 않음
        }
        /** 거래 조회. 유효 시간이 지나도록 승인이 없으면 이제 승인될 수 없어요(EXPIRED). */
        Pay find(String key) {
            var p = book.getOrDefault(key, Pay.NONE);
            return p == Pay.NONE && System.currentTimeMillis() - begun.get(key) > VALID ? Pay.EXPIRED : p;
        }
        /** 취소. 같은 결제를 두 번 취소해도 돈은 한 번만 돌아가요. */
        void cancel(String key) { if (book.replace(key, Pay.DONE, Pay.CANCELED)) canceled.incrementAndGet(); }
    }

    // #region pay
    /** 결제를 요청하기 직전. 내 확보가 살아 있을 때만 '확인 대기'로 바꿔요 */
    static boolean startPaying(Connection c, long order) throws SQLException {
        return write(c, """
            UPDATE seats SET state = 'CHECKING'
             WHERE order_id = ? AND state = 'HELD'
               AND held_until > now()""", order) == 1;
    }
    // #endregion

    // #region sweep
    /** 시간이 지난 확보를 풀어요. '확인 대기'는 건드리지 않아요 */
    static int sweep(Connection c) throws SQLException {
        return write(c, """
            UPDATE seats SET state = 'FREE', order_id = NULL
             WHERE state = 'HELD' AND held_until <= now()""");
    }
    // #endregion

    // #region settle
    /** 결과를 알게 됐을 때. 직접 받은 답, 통지, 조회가 모두 여기로 와요. 한 거래예요 */
    static void settle(Connection c, Pay result, long order) throws SQLException {
        c.setAutoCommit(false);
        if (result == Pay.DONE) {
            int mine = write(c, """
                UPDATE seats SET state = 'SOLD'
                 WHERE order_id = ? AND state <> 'FREE'""", order);
            write(c, "UPDATE orders SET state = ? WHERE id = ?",
                mine == 1 ? "TICKET" : "REFUNDING", order);   // 0이면 이미 남의 자리
        } else {                                                 // FAILED, EXPIRED
            write(c, """
                UPDATE seats SET state = 'FREE', order_id = NULL
                 WHERE order_id = ? AND state = 'CHECKING'""", order);
            write(c, "UPDATE orders SET state = 'CLOSED' WHERE id = ?", order);
        }
        c.commit(); c.setAutoCommit(true);
    }
    // #endregion

    // #region refund
    /** 적어 둔 환불을 실행해요. 같은 키라 다시 불러도 돈은 한 번만 돌아가요 */
    static void refundAll(Connection c, Payer payer) throws SQLException {
        for (var line : rows(c, """
                SELECT id, pay_key FROM orders WHERE state = 'REFUNDING'""")) {
            var cell = line.split(" \\| ");
            payer.cancel(cell[1]);
            write(c, "UPDATE orders SET state = 'REFUNDED' WHERE id = ?",
                Long.parseLong(cell[0]));
        }
    }
    // #endregion

    static void one(Way way, HikariDataSource db, Payer payer, int me, Random luck) throws Exception {
        long until = System.currentTimeMillis() + 5_000; Long order = null;
        while (order == null && System.currentTimeMillis() < until) {
            try (var c = db.getConnection()) {
                c.setAutoCommit(false);
                Integer seat = lab.Lab.one(c, "SELECT id FROM seats WHERE state = 'FREE' ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED");
                if (seat != null) {
                    order = lab.Lab.one(c, "INSERT INTO orders (seat, person) VALUES (?, ?) RETURNING id", seat, "U" + me);
                    write(c, "UPDATE seats SET state = 'HELD', order_id = ?, held_until = now() + ? * interval '1 millisecond', since = now() WHERE id = ?", order, HOLD, seat);
                }
                c.commit(); c.setAutoCommit(true);
            }
            if (order == null) Thread.sleep(50 + luck.nextInt(100));
        }
        if (order == null || luck.nextInt(10) == 0) return;                                          // 못 잡았거나, 잡아 두고 떠남
        Thread.sleep(luck.nextInt(900)); String key = "P" + order;
        try (var c = db.getConnection()) {
            if (way == Way.CHECK && !startPaying(c, order)) return;                                  // 확보가 끝났으면 결제를 시작하지 않아요
            write(c, "UPDATE orders SET pay_key = ?, state = 'PAYING', asked_at = now() WHERE id = ?", key, order);
        }
        var result = payer.approve(key);
        if (result != Pay.NONE) try (var c = db.getConnection()) { decide(way, c, result, order); }
    }

    static void decide(Way way, Connection c, Pay result, long order) throws SQLException {
        if (way == Way.LOOSE && result == Pay.DONE) {                                                // 자리를 다시 보지 않고 표를 줘요
            write(c, "UPDATE seats SET state = 'SOLD', order_id = ? WHERE id = (SELECT seat FROM orders WHERE id = ?)", order, order);
            write(c, "UPDATE orders SET state = 'TICKET' WHERE id = ?", order);
        } else settle(c, result, order);
    }

    // #region check
    /** 답이 안 온 결제를 물어봐요. 모르면(NONE, WAITING) 그대로 두고 또 물어요 */
    static void askAgain(Connection c, Payer payer) throws SQLException {
        for (var line : rows(c, """
                SELECT id, pay_key FROM orders
                 WHERE state = 'PAYING'
                   AND asked_at < now() - interval '300 milliseconds'""")) {
            var cell = line.split(" \\| "); long order = Long.parseLong(cell[0]);
            var now = payer.find(cell[1]);
            if (now != Pay.NONE && now != Pay.WAITING) settle(c, now, order);
        }
    }
    // #endregion

    static void run(Way way) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS seats, orders;
                CREATE TABLE seats (id int PRIMARY KEY, state text NOT NULL DEFAULT 'FREE', order_id bigint, held_until timestamptz, since timestamptz);
                CREATE TABLE orders (id bigserial PRIMARY KEY, seat int, person text, state text NOT NULL DEFAULT 'OPEN', pay_key text UNIQUE, asked_at timestamptz);
                CREATE INDEX ON seats (order_id)""");
            write(c, "INSERT INTO seats (id) SELECT generate_series(1, ?)", SEATS);
        }
        var longest = new AtomicLong();
        try (var db = pool(20)) {
            var payer = new Payer(key -> { try (var c = db.getConnection()) { decide(way, c, Pay.DONE, Long.parseLong(key.substring(1))); } catch (SQLException e) { throw new IllegalStateException(e); } });
            var beat = Executors.newScheduledThreadPool(3);
            for (int i = 0; i < 2; i++) beat.scheduleWithFixedDelay(() -> { try (var c = db.getConnection()) { refundAll(c, payer); } catch (Exception e) { e.printStackTrace(); } }, 0, 100, TimeUnit.MILLISECONDS);   // 둘이 함께 돌려도 돼요
            beat.scheduleWithFixedDelay(() -> { try (var c = db.getConnection()) { sweep(c);
                Double held = lab.Lab.one(c, "SELECT max(extract(epoch FROM now() - since) * 1000)::float8 FROM seats WHERE state IN ('HELD', 'CHECKING')");
                if (held != null) longest.accumulateAndGet(held.longValue(), Math::max); } catch (Exception e) { e.printStackTrace(); } }, 0, 50, TimeUnit.MILLISECONDS);
            if (way == Way.CHECK) beat.scheduleWithFixedDelay(() -> { try (var c = db.getConnection()) { askAgain(c, payer); } catch (Exception e) { e.printStackTrace(); } }, 0, 200, TimeUnit.MILLISECONDS);
            try (var crowd = Executors.newVirtualThreadPerTaskExecutor()) {
                var work = new ArrayList<Future<?>>();
                for (int i = 0; i < PEOPLE; i++) { int me = i; work.add(crowd.submit(() -> { one(way, db, payer, me, new Random(me)); return null; })); Thread.sleep(5); }
                for (var w : work) w.get();
            }
            Thread.sleep(3_000); beat.shutdownNow(); payer.clock.shutdown(); beat.awaitTermination(2, TimeUnit.SECONDS);
            try (var c = open()) {
                long twice = lab.Lab.one(c, "SELECT count(*) FROM (SELECT seat FROM orders WHERE state = 'TICKET' GROUP BY seat HAVING count(*) > 1) t");
                long sold = lab.Lab.one(c, "SELECT count(DISTINCT seat) FROM orders WHERE state = 'TICKET'"); int lost = 0;
                for (var e : payer.book.entrySet()) if (e.getValue() == Pay.DONE && !"TICKET".equals(lab.Lab.one(c, "SELECT state FROM orders WHERE pay_key = ?", e.getKey()))) lost++;
                say("  %s%s%s%s%s%.1f초", pad(way.title, 26), pad(twice + "석", 16), pad(payer.canceled.get() + "명", 9), pad(lost + "명", 20), pad(sold + "석", 9), longest.get() / 1000.0);
                if (way == Way.CHECK) check(twice == 0 && lost == 0, "이중 발권이나 표 없는 결제가 있어요");
            }
        }
    }

    public static void main(String[] args) throws Exception {
        say("[자리 100개를 420명이. 확보는 1초, 결제사의 유효 시간은 2.2초]");
        say("  %s%s%s%s%s%s", pad("시간이 지난 자리는", 26), pad("두 번 팔린 자리", 16), pad("환불", 9), pad("돈만 내고 표 없음", 20), pad("팔림", 9), "가장 오래 묶인 자리");
        for (var w : Way.values()) run(w);
    }
}
