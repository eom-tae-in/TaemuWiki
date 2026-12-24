package moduta;

import static moduta.Db.*;

import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 대여 60건이 돌아오는 밤 내내 프로세스를 계속 죽여요. 아침에 건별로 맞춰 봐요. */
class Night {
    static final int RIDES = 60;
    record Ride(String id, Instant started, Instant returned, Instant told) { }
    static class Worker implements AutoCloseable {
        final String[] args; Child child; Worker(String... args) throws Exception { this.args = args; start(); }
        void start() throws Exception { child = new Child(NightShift.class, args); }
        void kill() throws Exception { child.close(); start(); }
        @Override public void close() throws Exception { child.close(); }
    }

    public static void main(String[] args) throws Exception {
        Db.each(db -> { guarded(db, false); guarded(db, true); plain(db); });
    }
    static List<Ride> rides(Random r) {
        var out = new ArrayList<Ride>();
        for (int i = 1; i <= RIDES; i++) { var start = FeeTable.at("08:20:00").plusSeconds(r.nextInt(3600)); var end = start.plusSeconds(3000 + r.nextInt(4800)); out.add(new Ride("N" + i, start, end, end.plusSeconds(r.nextInt(4) == 0 ? 600 + r.nextInt(1200) : r.nextInt(30)))); }
        return out;
    }
    static void prepare(Db db, List<Ride> rides) throws Exception {
        db.run("fee.sql"); db.run("event.sql"); db.jdbc.sql("DELETE FROM rental").update(); db.jdbc.sql("DROP TABLE IF EXISTS plain_fee").update(); db.jdbc.sql("DROP TABLE IF EXISTS plain_reward").update();
        db.jdbc.sql("CREATE TABLE plain_fee (ride_id VARCHAR(24) NOT NULL, amount INTEGER NOT NULL)").update(); db.jdbc.sql("CREATE TABLE plain_reward (ride_id VARCHAR(24) NOT NULL, points INTEGER NOT NULL)").update();
        for (var r : rides) db.jdbc.sql("INSERT INTO rental VALUES ('A', ?, 1, ?, NULL)").params(r.id(), Charger.utc(r.started())).update();
    }
    /** 일꾼들을 띄우고, 0.5초마다 하나를 골라 죽여요. 손님의 앱은 반납이 될 때까지 다시 보내요. */
    static int shift(Db db, Topic topic, List<Ride> rides, String plain, String returns, int each, Runnable settled) throws Exception {
        var workers = new ArrayList<Worker>(); var ports = new ArrayList<Integer>(); String t0 = "" + (System.currentTimeMillis() + 3000); int kills = 0;
        try {
            for (int i = 0; i < 2; i++) { try (var s = new ServerSocket(0)) { ports.add(s.getLocalPort()); } workers.add(new Worker(db.name, topic.name, returns, t0, "" + ports.get(i))); }
            for (int i = 0; i < each; i++) workers.add(new Worker(db.name, topic.name, plain + "요금", t0));
            if (plain.isEmpty()) for (int i = 0; i < 2; i++) workers.add(new Worker(db.name, topic.name, "릴레이", t0));
            for (int i = 0; i < 2; i++) workers.add(new Worker(db.name, topic.name, plain + "보상", t0, "c" + i));
            for (var w : workers) w.child.hear("준비");
            var random = new Random(37); var last = rides.stream().map(Ride::told).max(Comparator.naturalOrder()).get();
            try (var clients = Executors.newVirtualThreadPerTaskExecutor()) {
                for (var r : rides) clients.submit(() -> { tell(ports, r, Long.parseLong(t0)); return null; });
                while (NightShift.now(Long.parseLong(t0)).isBefore(last)) { Thread.sleep(500); workers.get(random.nextInt(workers.size())).kill(); kills++; }
            }
            settled.run();
        } finally { for (var w : workers) w.close(); }
        return kills;
    }
    static void tell(List<Integer> ports, Ride r, long t0) throws Exception {
        while (NightShift.now(t0).isBefore(r.told())) Thread.sleep(50);
        try (var http = HttpClient.newHttpClient()) {
            for (int i = 0; ; i++) try { if (http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + ports.get(i % 2) + "/" + r.id() + "/" + r.returned())).timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200) return; Thread.sleep(100); } catch (java.io.IOException e) { Thread.sleep(150); }
        }
    }
    static void guarded(Db db, boolean settle) throws Exception {
        var rides = rides(new Random(1)); prepare(db, rides); var topic = Topic.fresh("night", 2);
        int kills = shift(db, topic, rides, "", settle ? "반납" : "정산 없는 반납", 2, () -> { for (int i = 0; i < 300 && Audit.problems(db).keySet().stream().anyMatch(k -> !k.startsWith("요금")); i++) pause(200); });
        var bad = Audit.problems(db); int fixes = db.count("fee_fix");
        say((settle ? "반납할 때 마지막 정산까지 한 판" : "처음 만든 판(정산은 요금 작업에만)") + ": 대여 %d건, 프로세스를 %d번 죽임", RIDES, kills);
        say("  토픽에 쌓인 소식 %d건, 받은 기록 %d건, 보상 %d건, 요금 보정 %d구간", topic.count(), db.count("receipt"), db.count("reward_grant"), fixes);
        say("  아침 대사: 문제 %d건, 요금 합 %,d원, 지갑 %,d점", bad.size(), rides.stream().mapToInt(r -> new Charger(db).net(r.id())).sum(), new Rewards(db).balance());
        bad.forEach((k, v) -> say("    %s: %s", k, String.join(", ", v)));
        must(bad.isEmpty() == settle && db.count("reward_grant") == RIDES, "" + bad);
    }
    static void plain(Db db) throws Exception {
        var rides = rides(new Random(1)); prepare(db, rides); var topic = Topic.fresh("night", 2);
        int kills = shift(db, topic, rides, "그냥 ", "그냥 반납", 1, () -> pause(12000));
        int feeLess = 0, feeMore = 0, none = 0, twice = 0, fee = 0, right = 0;
        for (var r : rides) {
            int should = 200 * FeeKt.blocks(FeeKt.RULE_1, r.started(), r.returned(), r.returned()), was = sum(db, "SELECT COALESCE(SUM(amount), 0) FROM plain_fee WHERE ride_id = ?", r.id()), paid = sum(db, "SELECT COUNT(*) FROM plain_reward WHERE ride_id = ?", r.id());
            right += should; fee += was; if (was < should) feeLess++; if (was > should) feeMore++; if (paid == 0) none++; if (paid > 1) twice++;
        }
        say("지킴이가 없는 판: 대여 %d건, 프로세스를 %d번 죽임", RIDES, kills);
        say("  요금을 덜 받은 대여 %d건, 더 받은 대여 %d건 (합 %,d원, 맞는 합 %,d원)", feeLess, feeMore, fee, right);
        say("  보상을 못 받은 대여 %d건, 두 번 넘게 받은 대여 %d건 (지급 %d번, 맞는 수 %d번)", none, twice, db.count("plain_reward"), RIDES);
        must(feeLess + feeMore + none + twice > 0, "이번에는 하나도 안 틀렸어요. 다시 돌려 보세요");
    }
    static int sum(Db db, String sql, String id) { return db.jdbc.sql(sql).param(id).query(Integer.class).single(); }
    static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}
